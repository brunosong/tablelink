package com.brunosong.tablelink.apply.jdbc;

import com.brunosong.tablelink.apply.application.port.out.TargetTable;
import com.brunosong.tablelink.apply.domain.RejectedByTargetException;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.util.Map;
import java.util.stream.Collectors;

// 나가는 포트 TargetTable 을 JdbcTemplate 으로 구현한다
@Component
class JdbcTargetTable implements TargetTable {

    @Override
    public void upsert(DataSource target, String table, Map<String, Object> key, Map<String, Object> row) {
        // 예: INSERT INTO "item" ("item_id", "title", "price_won") VALUES (?, ?, ?)
        //     ON CONFLICT ("item_id") DO UPDATE SET "title" = EXCLUDED."title", "price_won" = EXCLUDED."price_won"
        // 이미 있으면 고치고 없으면 넣는다. 같은 메시지가 두 번 와도 결과가 같다
        String columns = row.keySet().stream().map(JdbcTargetTable::quote).collect(Collectors.joining(", "));
        String values = row.keySet().stream().map(c -> "?").collect(Collectors.joining(", "));
        String conflict = key.keySet().stream().map(JdbcTargetTable::quote).collect(Collectors.joining(", "));

        String updates = row.keySet().stream()
                .filter(c -> !key.containsKey(c))                 // 키 컬럼은 고치지 않는다
                .map(c -> quote(c) + " = EXCLUDED." + quote(c))
                .collect(Collectors.joining(", "));

        String onConflict = updates.isEmpty() ? "DO NOTHING" : "DO UPDATE SET " + updates;   // 키 컬럼만 매핑하면 고칠 컬럼이 없다

        // 이름은 ? 로 넘길 수 없어 문자열로 붙인다. 그래서 quote 로 감싼다 (B2-4 실험)
        String sql = "INSERT INTO " + quote(table) + " (" + columns + ") VALUES (" + values + ") ON CONFLICT (" + conflict + ") " + onConflict;
        try {
            jdbc(target).update(sql, row.values().toArray());   // 값은 ? 로 넘긴다
        } catch (DataIntegrityViolationException e) {
            throw rejected(e);
        }
    }

    @Override
    public void delete(DataSource target, String table, Map<String, Object> key) {
        // 예: DELETE FROM "item" WHERE "item_id" = ?
        // 없는 행을 지워도 0행이 지워질 뿐 에러가 아니다. 두 번 와도 결과가 같다
        String where = key.keySet().stream().map(c -> quote(c) + " = ?").collect(Collectors.joining(" AND "));
        try {
            jdbc(target).update("DELETE FROM " + quote(table) + " WHERE " + where, key.values().toArray());
        } catch (DataIntegrityViolationException e) {
            throw rejected(e);
        }
    }

    // 행의 값 때문에 대상이 받지 않았다(제약 위반 등). 도메인 말로 바꿔 던진다
    // 연결이 끊긴 것 같은 다른 예외는 그대로 둔다. 에러 처리기가 계속 다시 해 본다
    private static RejectedByTargetException rejected(DataIntegrityViolationException e) {
        return new RejectedByTargetException(NestedExceptionUtils.getMostSpecificCause(e).getMessage(), e);
    }

    // 테이블·컬럼 이름을 큰따옴표로 감싼다. 이름 안의 " 는 "" 로 바꾼다
    // 그러면 이름에 무엇이 들어 있어도 SQL 이 아니라 "이름의 글자"로 읽힌다
    // 예: item_id = item_id OR item_id → "item_id = item_id OR item_id" (그런 컬럼 하나로 읽힘)
    private static String quote(String name) {
        return "\"" + name.replace("\"", "\"\"") + "\"";
    }

    // 유스케이스가 빌려 준 대상 DB 연결로 쓴다. JdbcTemplate 은 가벼워서 쓸 때마다 만든다
    private static JdbcTemplate jdbc(DataSource target) {
        return new JdbcTemplate(target);
    }
}
