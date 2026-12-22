package com.brunosong.tablelink.sync.domain;

import com.brunosong.tablelink.sync.ColumnMapping;

import java.util.List;
import java.util.regex.Pattern;

// 동기화: 원본 표 하나를, 칸 매핑대로, 대상 표 하나에 계속 따라가게 하는 것 (애그리거트)
// 저장 방식을 모른다. 저장은 유스케이스가 SyncRepository 포트로 한다
public class Sync {

    // 대상 표·칸 이름은 반영할 때 SQL 에 붙는다. 소문자 영문, 숫자, _ 만 받는다 (B2-4)
    private static final Pattern NAME = Pattern.compile("[a-z_][a-z0-9_]*");

    private Long id;                       // 저장해야 생긴다
    private final Long sourceDatabaseId;   // 고른 원본 DB (등록된 DB 의 id)
    private final String sourceTable;      // 예: public.product
    private final String sourceKeyColumn;  // 원본 기본 키 칸. DB 가 준 값이다 (예: id)
    private final Long targetDatabaseId;   // 고른 대상 DB
    private final String targetTable;      // 예: item
    private final String targetKeyColumn;  // 대상 기본 키 칸. DB 가 준 값이다 (예: item_id)
    private final List<ColumnMapping> columnMappings;
    private SyncStatus status;

    public Sync(Long sourceDatabaseId, String sourceTable, String sourceKeyColumn,
                Long targetDatabaseId, String targetTable, String targetKeyColumn,
                List<ColumnMapping> columnMappings) {
        checkName(targetTable);
        columnMappings.forEach(mapping -> checkName(mapping.targetColumn()));   // 기본 키 칸도 여기 들어 있다

        // 불변식 2: 원본 기본 키가 짝으로 가는 대상 칸이 대상 기본 키여야 한다
        // apply 는 Debezium 메시지 key(원본 기본 키)의 이름을 짝으로 바꿔 대상에서 행을 찾는다 (table-pick.md 4장)
        String keyGoesTo = columnMappings.stream()
                .filter(mapping -> mapping.sourceColumn().equals(sourceKeyColumn))
                .map(ColumnMapping::targetColumn)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "원본 기본 키 " + sourceKeyColumn + " 를 받는 대상 칸이 없다"));
        if (!keyGoesTo.equals(targetKeyColumn)) {
            throw new IllegalArgumentException("원본 기본 키 " + sourceKeyColumn + " 는 대상 기본 키 "
                    + targetKeyColumn + " 로 가야 한다: 지금은 " + keyGoesTo);
        }

        this.sourceDatabaseId = sourceDatabaseId;
        this.sourceTable = sourceTable;
        this.sourceKeyColumn = sourceKeyColumn;
        this.targetDatabaseId = targetDatabaseId;
        this.targetTable = targetTable;
        this.targetKeyColumn = targetKeyColumn;
        this.columnMappings = List.copyOf(columnMappings);
        this.status = SyncStatus.DRAFT;   // 만들면 시작 전이다
    }

    // 저장소에서 다시 꺼낼 때 쓴다. 이미 있던 동기화라 id 와 상태를 그대로 받는다
    public static Sync restore(Long id, Long sourceDatabaseId, String sourceTable, String sourceKeyColumn,
                               Long targetDatabaseId, String targetTable, String targetKeyColumn,
                               List<ColumnMapping> columnMappings, SyncStatus status) {
        Sync sync = new Sync(sourceDatabaseId, sourceTable, sourceKeyColumn,
                targetDatabaseId, targetTable, targetKeyColumn, columnMappings);
        sync.id = id;
        sync.status = status;
        return sync;
    }

    private static void checkName(String name) {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("대상 이름은 소문자 영문, 숫자, _ 만 쓸 수 있다: " + name);
        }
    }

    // 시작: 시작 전(DRAFT)인 것만 시작할 수 있다
    public void start() {
        changeStatus(SyncStatus.DRAFT, SyncStatus.RUNNING);
    }

    // 멈춤: 따라가는 중(RUNNING)인 것만 멈출 수 있다
    public void pause() {
        changeStatus(SyncStatus.RUNNING, SyncStatus.PAUSED);
    }

    // 다시 시작: 멈춘(PAUSED) 것만 다시 시작할 수 있다
    public void resume() {
        changeStatus(SyncStatus.PAUSED, SyncStatus.RUNNING);
    }

    // 지우기 전 검사: 따라가는 중에 지우면 커넥터와 원본 슬롯이 남는다. 먼저 멈춰야 한다
    public void checkDeletable() {
        if (status != SyncStatus.DRAFT && status != SyncStatus.PAUSED) {
            throw new IllegalStateException("시작 전이거나 멈춘 동기화만 지울 수 있다. 지금: " + status);
        }
    }

    // 시작한 적이 있나. 있으면 원본 쪽에 커넥터·슬롯이 있어 지울 때 정리해야 한다
    public boolean wasStarted() {
        return status != SyncStatus.DRAFT;
    }

    private void changeStatus(SyncStatus from, SyncStatus to) {
        if (status != from) {
            throw new IllegalStateException(from + " 인 동기화만 " + to + " 로 바꿀 수 있다. 지금: " + status);
        }
        status = to;
    }

    public Long getId() {
        return id;
    }

    public String getSourceTable() {
        return sourceTable;
    }

    public String getTargetTable() {
        return targetTable;
    }

    public String getTargetKeyColumn() {
        return targetKeyColumn;
    }

    public List<ColumnMapping> getColumnMappings() {
        return columnMappings;
    }

    public SyncStatus getStatus() {
        return status;
    }

    public Long getSourceDatabaseId() {
        return sourceDatabaseId;
    }

    public String getSourceKeyColumn() {
        return sourceKeyColumn;
    }

    public Long getTargetDatabaseId() {
        return targetDatabaseId;
    }
}
