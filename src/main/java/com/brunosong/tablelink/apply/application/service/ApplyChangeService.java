package com.brunosong.tablelink.apply.application.service;

import com.brunosong.tablelink.apply.DeleteFromTarget;
import com.brunosong.tablelink.apply.application.port.in.ApplyChange;
import com.brunosong.tablelink.apply.application.port.out.TargetTable;
import com.brunosong.tablelink.apply.domain.Change;
import com.brunosong.tablelink.apply.domain.NoSyncException;
import com.brunosong.tablelink.database.DatabaseConnections;
import com.brunosong.tablelink.sync.SyncMapping;
import com.brunosong.tablelink.sync.SyncMappings;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.util.Map;

@Slf4j
@Service
class ApplyChangeService implements ApplyChange, DeleteFromTarget {

    private final SyncMappings syncMappings;
    private final DatabaseConnections databaseConnections;
    private final TargetTable targetTable;

    ApplyChangeService(SyncMappings syncMappings, DatabaseConnections databaseConnections, TargetTable targetTable) {
        this.syncMappings = syncMappings;
        this.databaseConnections = databaseConnections;
        this.targetTable = targetTable;
    }

    @Override
    public void apply(Long syncId, String sourceTable, Change change) {
        // 토픽 이름의 동기화를 찾는다. 없으면 반영할 곳을 모르니 거절로 남긴다 (동기화를 지웠는데 남은 메시지)
        SyncMapping mapping = syncMappings.findById(syncId)
                .orElseThrow(() -> new NoSyncException(syncId));

        // 같은 커넥터가 신호 테이블의 변경도 보낸다. 이 동기화의 원본 테이블이 아니면 반영하지 않는다 (ADR 0003)
        if (!mapping.sourceTable().equals(sourceTable)) {
            log.info("동기화 {} 의 원본 테이블이 아니라 건너 뜀 table={}", syncId, sourceTable);
            return;
        }
        write(mapping, change);
    }

    @Override
    public void delete(String sourceTable, Map<String, Long> key) {
        // 다시 넣기: 거절된 변경에는 동기화 id 가 없어 원본 테이블 이름으로 찾는다. 쓰는 길은 반영과 같다
        SyncMapping mapping = syncMappings.findBySourceTable(sourceTable)
                .orElseThrow(() -> new NoSyncException(sourceTable));
        write(mapping, Change.delete(Map.<String, Object>copyOf(key)));
    }

    // 컬럼 매핑대로 이름을 바꿔 대상에 쓴다
    private void write(SyncMapping mapping, Change change) {
        Change mapped = change.mappedBy(mapping.columnMappings());
        DataSource target = databaseConnections.dataSource(mapping.targetDatabaseId());   // 동기화가 고른 대상 DB 의 연결을 빌린다

        switch (mapped.kind()) {
            case UPSERT -> targetTable.upsert(target, mapping.targetTable(), mapped.key(), mapped.row());
            case DELETE -> targetTable.delete(target, mapping.targetTable(), mapped.key());
        }
    }
}
