package com.brunosong.tablelink.apply.kafka;

import com.brunosong.tablelink.apply.application.port.in.ApplyChange;
import com.brunosong.tablelink.apply.domain.Change;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Debezium 메시지를 변경 하나(Change)로 바꿔 유스케이스에 넘긴다. Debezium 모양은 DebeziumMessage 로 풀어 여기서 끝난다
@Component
class ChangeListener {

    private static final Logger log = LoggerFactory.getLogger(ChangeListener.class);

    // 동기화마다 토픽이 따로 있다: tablelink_sync_{id}.{스키마}.{테이블} (ADR 0003). 이름의 앞부분이 동기화 id 다
    private static final Pattern SYNC_TOPIC = Pattern.compile("tablelink_sync_(\\d+)\\..+");

    private final JsonMapper jsonMapper;
    private final ApplyChange applyChange;

    ChangeListener(JsonMapper jsonMapper, ApplyChange applyChange) {
        this.jsonMapper = jsonMapper;
        this.applyChange = applyChange;
    }

    // 패턴에 맞는 토픽을 모두 듣는다. 동기화를 새로 시작해 생긴 토픽도 앱을 다시 켜지 않고 찾는다
    @KafkaListener(topicPattern = "tablelink_sync_\\d+\\..+")
    void onMessage(ConsumerRecord<String, String> record) {

        // 지운 뒤 디비지움이 값이 null 인 메시지(tombstone)를 하나 더 보낸다. 반영할 것이 없다
        if (record.value() == null) {
            log.info("tombstone 건너 뜀 key={}", record.key());
            return;
        }

        Long syncId = syncIdOf(record.topic());
        DebeziumMessage message = DebeziumMessage.parse(jsonMapper, record.key(), record.value());
        log.info("sync={} op={} key={}", syncId, message.op(), message.key());

        switch (message.op()) {
            case "r", "c", "u" -> applyChange.apply(syncId, message.sourceTable(), Change.upsert(message.key(), message.after()));
            case "d" -> applyChange.apply(syncId, message.sourceTable(), Change.delete(message.key()));
            default -> log.info("아직 처리하지 않는 op={}", message.op());   // t(TRUNCATE) 등
        }
    }

    private static Long syncIdOf(String topic) {
        Matcher matcher = SYNC_TOPIC.matcher(topic);
        matcher.matches();   // 듣는 패턴과 같은 모양이라 늘 맞는다
        return Long.valueOf(matcher.group(1));
    }
}
