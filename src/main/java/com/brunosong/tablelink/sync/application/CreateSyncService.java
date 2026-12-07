package com.brunosong.tablelink.sync.application;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.domain.Sync;
import com.brunosong.tablelink.sync.domain.SyncRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class CreateSyncService implements CreateSync {

    private final SyncRepository syncRepository;

    CreateSyncService(SyncRepository syncRepository) {
        this.syncRepository = syncRepository;
    }

    @Override
    @Transactional
    public Sync create(String sourceTable, String targetTable, String targetKeyColumn,
                       List<ColumnMapping> columnMappings) {
        Sync sync = new Sync(sourceTable, targetTable, targetKeyColumn, columnMappings);   // 규칙은 Sync 가 검사한다
        return syncRepository.save(sync);
    }
}
