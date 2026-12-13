package com.brunosong.tablelink.operation.persistence;

import com.brunosong.tablelink.operation.domain.RejectedChange;
import jakarta.persistence.*;

import java.time.Instant;

// 거절된 변경을 앱 DB 표(rejected_change) 모양으로 옮긴 것
// 표 모양: V1__create_rejected_change.sql, V5__rejected_change_readable.sql. partition, offset 은 SQL 예약어라 칸 이름을 길게 지었다
@Entity
@Table(name = "rejected_change")
class RejectedChangeJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id 는 DB 가 매긴다
    private Long id;
    private String topic;
    private int kafkaPartition;
    private long kafkaOffset;
    private String messageKey;
    private String messageValue;
    private String reason;
    private Instant rejectedAt;
    private String sourceTable;   // 칸 이름은 source_table, op, row_key (스프링이 낙타 이름을 _ 로 바꾼다)
    private String op;
    private String rowKey;

    protected RejectedChangeJpaEntity() {
        // JPA 가 DB 에서 읽어 올 때 쓴다
    }

    static RejectedChangeJpaEntity from(RejectedChange rejectedChange) {
        RejectedChangeJpaEntity entity = new RejectedChangeJpaEntity();
        entity.id = rejectedChange.getId();
        entity.topic = rejectedChange.getTopic();
        entity.kafkaPartition = rejectedChange.getPartition();
        entity.kafkaOffset = rejectedChange.getOffset();
        entity.messageKey = rejectedChange.getKey();
        entity.messageValue = rejectedChange.getValue();
        entity.reason = rejectedChange.getReason();
        entity.rejectedAt = rejectedChange.getRejectedAt();
        entity.sourceTable = rejectedChange.getSourceTable();
        entity.op = rejectedChange.getOp();
        entity.rowKey = rejectedChange.getRowKey();
        return entity;
    }

    RejectedChange toDomain() {
        return RejectedChange.restore(id, topic, kafkaPartition, kafkaOffset, messageKey, messageValue,
                sourceTable, op, rowKey, reason, rejectedAt);
    }
}
