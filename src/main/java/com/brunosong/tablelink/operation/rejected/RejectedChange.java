package com.brunosong.tablelink.operation.rejected;

import jakarta.persistence.*;

import java.time.Instant;

// 거절된 변경: 행의 값 때문에 대상이 받지 않은 변경 하나. 받은 메시지를 그대로 남긴다
@Entity
@Table(name = "rejected_change")
public class RejectedChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id 는 DB 가 매긴다 (IDENTITY 칸)
    private Long id;

    private String topic;
    private int kafkaPartition;
    private long kafkaOffset;
    private String messageKey;
    private String messageValue;
    private String reason;
    private Instant rejectedAt;

    protected RejectedChange() {
        // JPA 가 DB 에서 읽어 올 때 쓴다
    }

    RejectedChange(String topic, int kafkaPartition, long kafkaOffset,
                   String messageKey, String messageValue, String reason, Instant rejectedAt) {
        this.topic = topic;
        this.kafkaPartition = kafkaPartition;
        this.kafkaOffset = kafkaOffset;
        this.messageKey = messageKey;
        this.messageValue = messageValue;
        this.reason = reason;
        this.rejectedAt = rejectedAt;
    }

}
