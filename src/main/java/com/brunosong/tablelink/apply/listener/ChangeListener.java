package com.brunosong.tablelink.apply.listener;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class ChangeListener {

    private static final Logger log = LoggerFactory.getLogger(ChangeListener.class);

    private final JsonMapper jsonMapper;

    ChangeListener(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    // 1단계 : 메시지 모양을 보려고 키와 값을 그대로 찍는다.
    @KafkaListener(topics = "tablelink.public.product")
    void onMessage(ConsumerRecord<String, String> record) {
        // 키와 값 모두 {"schema": ..., "payload": ...} 로 감싸여 온다. 쓸 것은 payload 뿐이다.
        JsonNode key = jsonMapper.readTree(record.key()).get("payload");
        JsonNode value = jsonMapper.readTree(record.value()).get("payload");

        String op = value.get("op").asString(); //r, c, u, d
        JsonNode after = value.get("after");    // 바뀐 뒤의 행. d 이면 null

        log.info("op={} id={} after={}", op, key.get("id").asLong(), after);
    }
}
