package com.brunosong.tablelink.operation.persistence;

import com.brunosong.tablelink.operation.domain.RejectedChange;
import jakarta.persistence.*;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Map;

// 거절된 변경을 앱 DB 테이블(rejected_change) 모양으로 옮긴 것
// 테이블 모양: V1__create_rejected_change.sql, V5__rejected_change_readable.sql, V6__rejected_change_status.sql. partition, offset 은 SQL 예약어라 컬럼 이름을 길게 지었다
@Entity
@Table(name = "rejected_change")
class RejectedChangeJpaEntity {

    // 원본 키는 DB 에 JSON 으로 남긴다: {"id":310}. 도메인은 Map 으로 들고, 글자 모양은 여기만 안다
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Object>> COLUMNS = new TypeReference<>() {};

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
    private String sourceTable;   // 컬럼 이름은 source_table, op, row_key (스프링이 낙타 이름을 _ 로 바꾼다)
    private String op;
    private String rowKey;
    @Enumerated(EnumType.STRING)   // 컬럼에는 LEFT, RETRIED 글자로 남긴다
    private RejectedChange.Status status;
    private Instant retriedAt;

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
        entity.rowKey = JSON.writeValueAsString(rejectedChange.getRowKey());
        entity.status = rejectedChange.getStatus();
        entity.retriedAt = rejectedChange.getRetriedAt();
        return entity;
    }

    RejectedChange toDomain() {
        return RejectedChange.restore(id, topic, kafkaPartition, kafkaOffset, messageKey, messageValue,
                sourceTable, op, JSON.readValue(rowKey, COLUMNS), reason, rejectedAt, status, retriedAt);
    }
}
