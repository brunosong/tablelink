package com.brunosong.tablelink.apply.kafka;

import com.brunosong.tablelink.apply.application.port.in.ApplyChange;
import com.brunosong.tablelink.apply.domain.Change;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

// Debezium 메시지를 변경 하나(Change)로 바꿔 유스케이스에 넘긴다. Debezium 말(op, payload)은 여기서 끝난다
@Component
class ChangeListener {

    private static final Logger log = LoggerFactory.getLogger(ChangeListener.class);

    private static final TypeReference<Map<String, Object>> COLUMNS = new TypeReference<>() {};

    private final JsonMapper jsonMapper;
    private final ApplyChange applyChange;

    ChangeListener(JsonMapper jsonMapper, ApplyChange applyChange) {
        this.jsonMapper = jsonMapper;
        this.applyChange = applyChange;
    }

    @KafkaListener(topics = "tablelink.public.product")
    void onMessage(ConsumerRecord<String, String> record) {

        // 지운 뒤 디비지움이 값이 null 인 메시지(tombstone)를 하나 더 보낸다. 반영할 것이 없다
        if (record.value() == null) {
            log.info("tombstone 건너 뜀 key={}", record.key());
            return;
        }

        // 키와 값 모두 {"schema": ..., "payload": ...} 로 감싸여 온다. 쓸 것은 payload 뿐이다
        Map<String, Object> key = toColumns(jsonMapper.readTree(record.key()).get("payload"));
        JsonNode value = jsonMapper.readTree(record.value()).get("payload");
        String op = value.get("op").asString();   // r, c, u, d

        log.info("op={} key={}", op, key);

        JsonNode source = value.get("source");   // 어디서 왔나: {"schema": "public", "table": "product", ...}
        String sourceTable = source.get("schema").asString() + "." + source.get("table").asString();

        // r(처음 읽기), c(넣기), u(고치기)는 모두 "대상에 이 행이 있게 하라"다
        switch (op) {
            case "r", "c", "u" -> applyChange.apply(sourceTable, Change.upsert(key, toColumns(value.get("after"))));
            case "d" -> applyChange.apply(sourceTable, Change.delete(key));
            default -> log.info("아직 처리하지 않는 op={}", op);   // t(TRUNCATE) 등
        }
    }

    // {"id": 1, "name": "볼펜"} 같은 JSON 을 칸 이름 → 값으로 바꾼다
    private Map<String, Object> toColumns(JsonNode node) {
        return jsonMapper.convertValue(node, COLUMNS);
    }
}
