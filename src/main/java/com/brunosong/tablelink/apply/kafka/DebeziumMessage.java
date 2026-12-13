package com.brunosong.tablelink.apply.kafka;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

// Debezium 메시지 하나를 푼 것. Debezium 모양(schema/payload, op, source)을 아는 곳은 여기 하나다
// 반영(ChangeListener)과 거절(ErrorHandlerConfig)이 같이 쓴다
record DebeziumMessage(String sourceTable, String op, Map<String, Object> key, Map<String, Object> after) {

    private static final TypeReference<Map<String, Object>> COLUMNS = new TypeReference<>() {};

    // 값이 null 인 메시지(tombstone)는 부르기 전에 거른다
    static DebeziumMessage parse(JsonMapper jsonMapper, String key, String value) {
        // 키와 값 모두 {"schema": ..., "payload": ...} 로 감싸여 온다. 쓸 것은 payload 뿐이다
        JsonNode payload = jsonMapper.readTree(value).get("payload");

        JsonNode source = payload.get("source");   // 어디서 왔나: {"schema": "public", "table": "product", ...}
        String sourceTable = source.get("schema").asString() + "." + source.get("table").asString();

        return new DebeziumMessage(
                sourceTable,
                payload.get("op").asString(),   // r, c, u, d
                jsonMapper.convertValue(jsonMapper.readTree(key).get("payload"), COLUMNS),
                jsonMapper.convertValue(payload.get("after"), COLUMNS));   // d 는 after 가 null 이다
    }
}
