package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.sync.SyncMapping;
import com.brunosong.tablelink.sync.SyncMappings;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
class SyncMappingsService implements SyncMappings {

    private final SyncRepository syncRepository;

    SyncMappingsService(SyncRepository syncRepository) {
        this.syncRepository = syncRepository;
    }

    @Override
    public Optional<SyncMapping> findBySourceTable(String sourceTable) {
        return syncRepository.findBySourceTable(sourceTable)
                .map(sync -> new SyncMapping(sync.getTargetTable(), sync.getTargetKeyColumn(),
                        sync.getColumnMappings()));
    }
}
