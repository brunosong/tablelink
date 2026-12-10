package com.brunosong.tablelink.apply.application.service;

import com.brunosong.tablelink.apply.application.port.in.ApplyChange;
import com.brunosong.tablelink.apply.application.port.out.TargetTable;
import com.brunosong.tablelink.apply.domain.Change;
import com.brunosong.tablelink.apply.domain.NoSyncException;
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
        // 저장된 동기화에서 칸 매핑을 찾는다. 없으면 반영할 곳을 모르니 거절로 남긴다
        SyncMapping mapping = syncMappings.findBySourceTable(sourceTable)
                .orElseThrow(() -> new NoSyncException(sourceTable));

        Change mapped = change.mappedBy(mapping.columnMappings());

        switch (mapped.kind()) {
            case UPSERT -> targetTable.upsert(mapping.targetTable(), mapped.key(), mapped.row());
            case DELETE -> targetTable.delete(mapping.targetTable(), mapped.key());
        }
    }
}
