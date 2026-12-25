package com.brunosong.tablelink.sync.persistence;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.domain.Failure;
import com.brunosong.tablelink.sync.domain.Sync;
import com.brunosong.tablelink.sync.domain.SyncStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.List;

// 동기화를 앱 DB 테이블(sync, sync_column_mapping) 모양으로 옮긴 것. 도메인 Sync 와 옮겨 담는다
// 테이블 모양: V3__create_sync.sql, V8__sync_picked_databases.sql, V9__sync_failure.sql
@Entity
@Table(name = "sync")
class SyncJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)   // id 는 DB 가 매긴다
    private Long id;
    private Long sourceDatabaseId;
    private String sourceTable;
    private String sourceKeyColumn;
    private Long targetDatabaseId;
    private String targetTable;
    private String targetKeyColumn;

    // 컬럼 매핑은 따로 id 가 없는 값 목록이다. sync_column_mapping 테이블에 sync_id 로 묶어 둔다
    @ElementCollection
    @CollectionTable(name = "sync_column_mapping", joinColumns = @JoinColumn(name = "sync_id"))
    private List<ColumnMappingRow> columnMappings;

    @Enumerated(EnumType.STRING)   // 테이블에는 DRAFT 같은 이름으로 적는다. 순서 번호로 적으면 상태를 끼워 넣을 때 뜻이 바뀐다
    private SyncStatus status;

    // 실패했을 때만 채운다 (V9). 도메인에서는 Failure 하나로 묶여 있다
    private String failureCause;
    private String failureDetail;
    private Instant failedAt;

    protected SyncJpaEntity() {
        // JPA 가 DB 에서 읽어 올 때 쓴다
    }

    static SyncJpaEntity from(Sync sync) {
        SyncJpaEntity entity = new SyncJpaEntity();
        entity.id = sync.getId();
        entity.sourceDatabaseId = sync.getSourceDatabaseId();
        entity.sourceTable = sync.getSourceTable();
        entity.sourceKeyColumn = sync.getSourceKeyColumn();
        entity.targetDatabaseId = sync.getTargetDatabaseId();
        entity.targetTable = sync.getTargetTable();
        entity.targetKeyColumn = sync.getTargetKeyColumn();
        entity.columnMappings = sync.getColumnMappings().stream()
                .map(mapping -> new ColumnMappingRow(mapping.sourceColumn(), mapping.targetColumn()))
                .toList();
        entity.status = sync.getStatus();
        Failure failure = sync.getFailure();
        if (failure != null) {
            entity.failureCause = failure.cause();
            entity.failureDetail = failure.detail();
            entity.failedAt = failure.since();
        }
        return entity;
    }

    // 컬럼 매핑 목록은 쓸 때 읽는다(lazy). 그래서 트랜잭션 안에서 불러야 한다
    Sync toDomain() {
        List<ColumnMapping> mappings = columnMappings.stream()
                .map(row -> new ColumnMapping(row.sourceColumn(), row.targetColumn()))
                .toList();
        // 셋은 늘 함께 채워진다. 때가 없으면 실패하지 않은 것이다
        Failure failure = failedAt == null ? null : new Failure(failureCause, failureDetail, failedAt);
        return Sync.restore(id, sourceDatabaseId, sourceTable, sourceKeyColumn,
                targetDatabaseId, targetTable, targetKeyColumn, mappings, status, failure);
    }

    // sync_column_mapping 테이블의 한 줄
    @Embeddable
    record ColumnMappingRow(String sourceColumn, String targetColumn) {
    }
}
