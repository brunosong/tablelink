package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.sync.application.port.in.FindSyncs;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
class FindSyncsService implements FindSyncs {

    private final SyncRepository syncRepository;

    FindSyncsService(SyncRepository syncRepository) {
        this.syncRepository = syncRepository;
    }

    @Override
    public List<Sync> findAll() {
        return syncRepository.findAll();
    }
}
