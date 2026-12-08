package com.brunosong.tablelink.apply.jdbc;

import com.brunosong.tablelink.apply.application.TargetTable;
import com.brunosong.tablelink.apply.domain.RejectedByTargetException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Map;

// 나가는 포트 TargetTable 을 JdbcTemplate 으로 구현한다
@Component
class JdbcTargetTable implements TargetTable {

    // 칸 매핑(지금은 코드에 박아 둔다): product.id -> item_id, name -> title, price -> price_won
    // 이미 있으면 고치고 없으면 넣는다. 같은 메시지가 두 번 와도 결과가 같다
    private static final String UPSERT = """
                  INSERT INTO item (item_id, title, price_won) VALUES (?,?,?)
                  ON CONFLICT (item_id) DO UPDATE SET title = EXCLUDED.title, price_won = EXCLUDED.price_won
                  """;

    // 없는 행을 지워도 0행이 지워질 뿐 에러가 아니다. 두 번 와도 결과가 같다
    private static final String DELETE = "DELETE FROM item WHERE item_id = ?";

    private final JdbcTemplate target;

    JdbcTargetTable(@Value("${tablelink.target.url}") String url,
                    @Value("${tablelink.target.username}") String username,
                    @Value("${tablelink.target.password}") String password) {
        // 대상 DB 연결은 빈으로 만들지 않고 여기서 만든다. 빈으로 만들면 앱 DB 자동 설정이 꺼진다
        DataSource dataSource = DataSourceBuilder.create().url(url).username(username).password(password).build();
        this.target = new JdbcTemplate(dataSource);
    }

    @Override
    public void upsert(Map<String, Object> row) {
        try {
            target.update(UPSERT, row.get("id"), row.get("name"), row.get("price"));
        } catch (DataIntegrityViolationException e) {
            throw rejected(e);
        }
    }

    @Override
    public void delete(Map<String, Object> key) {
        try {
            target.update(DELETE, key.get("id"));
        } catch (DataIntegrityViolationException e) {
            throw rejected(e);
        }
    }

    // 행의 값 때문에 대상이 받지 않았다(제약 위반 등). 도메인 말로 바꿔 던진다
    // 연결이 끊긴 것 같은 다른 예외는 그대로 둔다. 에러 처리기가 계속 다시 해 본다
    private static RejectedByTargetException rejected(DataIntegrityViolationException e) {
        return new RejectedByTargetException(NestedExceptionUtils.getMostSpecificCause(e).getMessage(), e);
    }
}
