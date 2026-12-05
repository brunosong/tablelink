package com.brunosong.tablelink.apply.listener;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ChangeListener {

    private static final Logger log = LoggerFactory.getLogger(ChangeListener.class);

    // 1단계 : 메시지 모양을 보려고 키와 값을 그대로 찍는다.
    @KafkaListener(topics = "tablelink.public.product")
    void onMessage(ConsumerRecord<String, String> record) {
        log.info("offset={} key={} value={}", record.offset(), record.key(), record.value());
    }
}
