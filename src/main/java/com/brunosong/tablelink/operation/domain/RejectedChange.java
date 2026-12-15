package com.brunosong.tablelink.operation.domain;

import lombok.Getter;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

// 거절된 변경: 행의 값 때문에 대상이 받지 않은 변경 하나 (애그리거트)
// 받은 메시지를 그대로 남긴다. 나중에 운영자가 보고, 고쳐서 다시 넣는다
@Getter
public class RejectedChange {

    private Long id;                  // 저장해야 생긴다
    private final String topic;       // 어디서 온 메시지인가 (다시 넣을 때 쓴다)
    private final int partition;
    private final long offset;
    private final String key;         // 받은 메시지 그대로
    private final String value;
    private final String reason;      // 대상이 준 거절 이유
    private final Instant rejectedAt;
    private final String sourceTable; // 사람이 읽을 것: 원본 표, 종류(c, u, d, r), 원본 키
    private final String op;
    private final Map<String, Object> rowKey;

    public RejectedChange(String topic, int partition, long offset,
                          String key, String value,
                          String sourceTable, String op, Map<String, Object> rowKey,
                          String reason, Instant rejectedAt) {
        this.topic = topic;
        this.partition = partition;
        this.offset = offset;
        this.key = key;
        this.value = value;
        this.reason = reason;
        this.rejectedAt = rejectedAt;

        this.sourceTable = sourceTable;
        this.op = op;
        this.rowKey = rowKey;
    }

    // 저장소에서 다시 꺼낼 때 쓴다. 이미 남은 거절이라 id 를 그대로 받는다
    public static RejectedChange restore(Long id, String topic, int partition, long offset,
                                         String key, String value,
                                         String sourceTable, String op, Map<String, Object> rowKey,
                                         String reason, Instant rejectedAt) {
        RejectedChange rejectedChange = new RejectedChange(topic, partition, offset, key, value,
                sourceTable, op, rowKey, reason, rejectedAt);
        rejectedChange.id = id;
        return rejectedChange;
    }

    // 다시 넣을 원본 키: 칸 이름 → 숫자. 숫자 키만 다시 넣는다 (retry.md 7장)
    // 다시 넣기는 키 값을 신호의 filter 에 글자로 붙인다. 숫자가 아니면 여기서 막는다
    public Map<String, Long> numericKey() {
        Map<String, Long> numeric = new LinkedHashMap<>();   // 칸 순서를 지킨다
        rowKey.forEach((column, value) -> {
            // JSON 의 작은 수는 Integer 로, 큰 수는 Long 으로 읽힌다. 둘 다 받는다
            if (!(value instanceof Integer || value instanceof Long)) {
                throw new IllegalStateException("숫자 키만 다시 넣을 수 있다: " + column + " = " + value);
            }
            numeric.put(column, ((Number) value).longValue());
        });
        return numeric;
    }

}
