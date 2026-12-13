package com.brunosong.tablelink.operation.domain;

import java.time.Instant;

// 거절된 변경: 행의 값 때문에 대상이 받지 않은 변경 하나 (애그리거트)
// 받은 메시지를 그대로 남긴다. 나중에 운영자가 보고, 고쳐서 다시 넣는다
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
    private final String rowKey;

    public RejectedChange(String topic, int partition, long offset,
                          String key, String value,
                          String sourceTable, String op, String rowKey,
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

    public Long getId() { return id; }
    public String getTopic() { return topic; }
    public int getPartition() { return partition; }
    public long getOffset() { return offset; }
    public String getKey() { return key; }
    public String getValue() { return value; }
    public String getReason() { return reason; }
    public Instant getRejectedAt() { return rejectedAt; }

    public String getSourceTable() {
        return sourceTable;
    }

    public String getOp() {
        return op;
    }

    public String getRowKey() {
        return rowKey;
    }
}
