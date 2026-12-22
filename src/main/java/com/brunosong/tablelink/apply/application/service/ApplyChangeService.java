package com.brunosong.tablelink.apply.application.service;

import com.brunosong.tablelink.apply.DeleteFromTarget;
import com.brunosong.tablelink.apply.application.port.in.ApplyChange;
import com.brunosong.tablelink.apply.application.port.out.TargetTable;
import com.brunosong.tablelink.apply.domain.Change;
import com.brunosong.tablelink.apply.domain.NoSyncException;
import com.brunosong.tablelink.sync.SyncMapping;
import com.brunosong.tablelink.sync.SyncMappings;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
class ApplyChangeService implements ApplyChange, DeleteFromTarget {

    private final SyncMappings syncMappings;
    private final TargetTable targetTable;

    ApplyChangeService(SyncMappings syncMappings, TargetTable targetTable) {
        this.syncMappings = syncMappings;
        this.targetTable = targetTable;
    }

    @Override
    public void apply(String sourceTable, Change change) {
        // 저장된 동기화에서 컬럼 매핑을 찾는다. 없으면 반영할 곳을 모르니 거절로 남긴다
        SyncMapping mapping = syncMappings.findBySourceTable(sourceTable)
                .orElseThrow(() -> new NoSyncException(sourceTable));

        Change mapped = change.mappedBy(mapping.columnMappings());

        switch (mapped.kind()) {
            case UPSERT -> targetTable.upsert(mapping.targetTable(), mapped.key(), mapped.row());
            case DELETE -> targetTable.delete(mapping.targetTable(), mapped.key());
        }
    }

    @Override
    public void delete(String sourceTable, Map<String, Long> key) {
        // Kafka 의 d 메시지를 반영할 때와 같은 길로 간다: 컬럼 매핑 찾기 → 키 이름 바꾸기 → 대상에서 지우기
        apply(sourceTable, Change.delete(Map.<String, Object>copyOf(key)));
    }
}
