package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.database.DatabaseConnections;
import com.brunosong.tablelink.sync.RereadSource;
import com.brunosong.tablelink.sync.application.port.out.ChangeCapture;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
class RereadSourceService implements RereadSource {

    private final SyncRepository syncRepository;
    private final ChangeCapture changeCapture;
    private final DatabaseConnections databaseConnections;

    RereadSourceService(SyncRepository syncRepository, ChangeCapture changeCapture,
                        DatabaseConnections databaseConnections) {
        this.syncRepository = syncRepository;
        this.changeCapture = changeCapture;
        this.databaseConnections = databaseConnections;
    }

    @Override
    public boolean reread(String sourceTable, Map<String, Long> key) {
        // 동기화가 지워졌으면 커넥터도 신호 테이블도 없다
        Sync sync = syncRepository.findBySourceTable(sourceTable)
                .orElseThrow(() -> new IllegalStateException("원본 테이블 " + sourceTable + " 의 동기화가 없다"));
        // 동기화가 고른 원본 DB 의 연결을 빌려 넘긴다 (picked-db.md)
        return changeCapture.reread(sync, databaseConnections.dataSource(sync.getSourceDatabaseId()), key);
    }
}
