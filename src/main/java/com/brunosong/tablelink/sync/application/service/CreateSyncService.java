package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.port.in.CreateSync;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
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
    public Sync create(Long sourceDatabaseId, String sourceTable, String sourceKeyColumn,
                       Long targetDatabaseId, String targetTable, String targetKeyColumn,
                       List<ColumnMapping> columnMappings) {
        if (syncRepository.existsByTargetTable(targetTable)) {   // 여러 동기화를 봐야 하는 규칙이라 유스케이스가 검사한다
            throw new IllegalArgumentException("대상 테이블 " + targetTable + " 에는 이미 동기화가 있다");
        }

        Sync sync = new Sync(sourceDatabaseId, sourceTable, sourceKeyColumn,
                targetDatabaseId, targetTable, targetKeyColumn, columnMappings);   // 한 동기화 안의 규칙은 Sync 가 검사한다
        return syncRepository.save(sync);
    }
}
