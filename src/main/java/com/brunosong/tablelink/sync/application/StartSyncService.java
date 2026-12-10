package com.brunosong.tablelink.sync.application;

import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class StartSyncService implements StartSync {

    private final SyncRepository syncRepository;
    private final ChangeCapture changeCapture;

    StartSyncService(SyncRepository syncRepository, ChangeCapture changeCapture) {
        this.syncRepository = syncRepository;
        this.changeCapture = changeCapture;
    }

    @Override
    @Transactional
    public void start(Long syncId) {
        Sync sync = syncRepository.findById(syncId)
                .orElseThrow(() -> new IllegalArgumentException("없는 동기화다: " + syncId));

        sync.start();                // 규칙 먼저: DRAFT 가 아니면 여기서 막혀 커넥터를 만들지 않는다
        changeCapture.start(sync);   // 커넥터를 만든다. 실패하면 예외로 끝나 상태는 DRAFT 그대로다
        syncRepository.save(sync);   // RUNNING 으로 남긴다
    }
}
