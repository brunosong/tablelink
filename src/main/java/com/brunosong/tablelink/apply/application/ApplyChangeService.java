package com.brunosong.tablelink.apply.application;

import com.brunosong.tablelink.apply.domain.Change;
import com.brunosong.tablelink.sync.SyncMapping;
import com.brunosong.tablelink.sync.SyncMappings;
import org.springframework.stereotype.Service;

@Service
class ApplyChangeService implements ApplyChange {

    private final SyncMappings syncMappings;
    private final TargetTable targetTable;

    ApplyChangeService(SyncMappings syncMappings, TargetTable targetTable) {
        this.syncMappings = syncMappings;
        this.targetTable = targetTable;
    }

    @Override
    public void apply(String sourceTable, Change change) {
        // 저장된 동기화에서 칸 매핑을 찾는다. 없을 때 어떻게 할지는 B2-5 에서 실험으로 정한다
        SyncMapping mapping = syncMappings.findBySourceTable(sourceTable)
                .orElseThrow(() -> new IllegalStateException("원본 표 " + sourceTable + " 에 동기화가 없다"));

        Change mapped = change.mappedBy(mapping.columnMappings());

        switch (mapped.kind()) {
            case UPSERT -> targetTable.upsert(mapping.targetTable(), mapped.key(), mapped.row());
            case DELETE -> targetTable.delete(mapping.targetTable(), mapped.key());
        }
    }
}
