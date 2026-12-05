package com.brunosong.tablelink.apply.listener;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;

@Component
public class ChangeListener {

    private static final Logger log = LoggerFactory.getLogger(ChangeListener.class);

    // 칸 매핑(지금은 코드에 박아 둔다): product.id -> item_id, name -> title, price -> price_won
    // 이미 있으면 고치고 없으면 넣는다. 같은 메시지가 두 번 와도 결과가 같다.
    private static final String UPSERT = """
                INSERT INTO item (item_id, title, price_won) VALUES (?,?,?)
                ON CONFLICT (item_id) DO UPDATE SET title = EXCLUDED.title, price_won = EXCLUDED.price_won
            """;

    // 없는 행을 지워도 0행이 지워질 뿐 에러가 아니다. 두 번 와도 결과가 같다
    private static final String DELETE = "DELETE FROM item WHERE item_id = ?";

    private final JsonMapper jsonMapper;
    private final JdbcTemplate target;

    ChangeListener(JsonMapper jsonMapper,
                   @Value("${tablelink.target.url}") String url,
                   @Value("${tablelink.target.username}") String username,
                   @Value("${tablelink.target.password}") String password) {
        this.jsonMapper = jsonMapper;
        // 대상 DB 연결은 빈으로 만들지 않고 여기서 만든다. 빈으로 만들면 앱 DB 자동 설정이 꺼진다
        DataSource dataSource = DataSourceBuilder.create().url(url).username(username).password(password).build();
        this.target = new JdbcTemplate(dataSource);
    }

    @KafkaListener(topics = "tablelink.public.product")
    void onMessage(ConsumerRecord<String, String> record) {

        // 지운 뒤 디비지움 이 값이 null 인 메시지(tombstone)를 하나 더 보낸다. 반영할 것이 없다
        if (record.value() == null) {
            log.info("tombstone 건너 뜀 key={}", record.key());
            return;
        }

        // 키와 값 모두 {"schema": ..., "payload": ...} 로 감싸여 온다. 쓸 것은 payload 뿐이다.
        JsonNode key = jsonMapper.readTree(record.key()).get("payload");
        JsonNode value = jsonMapper.readTree(record.value()).get("payload");

        String op = value.get("op").asString(); //r, c, u, d
        JsonNode after = value.get("after");    // 바뀐 뒤의 행. d 이면 null

        log.info("op={} id={} after={}", op, key.get("id").asLong(), after);

        switch (op) {
            case "r","c","u" -> target.update(UPSERT,
                    after.get("id").asLong(), after.get("name").asString(),
                    after.get("price").asInt());
            case "d" -> target.update(DELETE, key.get("id").asLong());
            default -> log.info("아직 처리하지 않는 op={}", op);    // t(TRUNCATE) 등
        }
    }
}
