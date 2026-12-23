package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.database.DatabaseConnections;
import com.brunosong.tablelink.sync.application.port.in.ControlSync;
import com.brunosong.tablelink.sync.application.port.out.ChangeCapture;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;

@Service
class ControlSyncService implements ControlSync {

    private final SyncRepository syncRepository;
    private final ChangeCapture changeCapture;
    private final DatabaseConnections databaseConnections;

    ControlSyncService(SyncRepository syncRepository, ChangeCapture changeCapture,
                       DatabaseConnections databaseConnections) {
        this.syncRepository = syncRepository;
        this.changeCapture = changeCapture;
        this.databaseConnections = databaseConnections;
    }

    @Override
    @Transactional
    public void start(Long syncId) {
        Sync sync = find(syncId);
        sync.start();                // 규칙 먼저: DRAFT 가 아니면 여기서 막혀 커넥터를 만들지 않는다
        changeCapture.start(sync, sourceOf(sync),
                databaseConnections.address(sync.getSourceDatabaseId()));   // 커넥터를 만든다. 실패하면 예외로 끝나 상태는 DRAFT 그대로다
        syncRepository.save(sync);   // RUNNING 으로 남긴다
    }

    @Override
    @Transactional
    public void pause(Long syncId) {
        Sync sync = find(syncId);
        sync.pause();                // RUNNING 인 것만
        changeCapture.pause(sync);
        syncRepository.save(sync);   // PAUSED
    }

    @Override
    @Transactional
    public void resume(Long syncId) {
        Sync sync = find(syncId);
        sync.resume();               // PAUSED 인 것만
        changeCapture.resume(sync);
        syncRepository.save(sync);   // RUNNING
    }

    @Override
    @Transactional
    public void delete(Long syncId) {
        Sync sync = find(syncId);
        sync.checkDeletable();             // 시작 전이거나 멈춘 것만
        if (sync.wasStarted()) {
            changeCapture.remove(sync, sourceOf(sync));    // 원본 쪽부터 치운다. 실패하면 앱 DB 의 동기화는 남아 다시 지울 수 있다
        }
        syncRepository.delete(sync);
    }

    // 동기화가 고른 원본 DB 의 연결을 빌린다 (picked-db.md)
    private DataSource sourceOf(Sync sync) {
        return databaseConnections.dataSource(sync.getSourceDatabaseId());
    }

    private Sync find(Long syncId) {
        return syncRepository.findById(syncId)
                .orElseThrow(() -> new IllegalArgumentException("없는 동기화다: " + syncId));
    }
}
