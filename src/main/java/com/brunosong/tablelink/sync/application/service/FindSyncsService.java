package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.DatabaseConnections;
import com.brunosong.tablelink.database.DatabaseInfo;
import com.brunosong.tablelink.sync.CaptureStatus;
import com.brunosong.tablelink.sync.SyncDetail;
import com.brunosong.tablelink.sync.SyncDetails;
import com.brunosong.tablelink.sync.application.port.in.FindSyncs;
import com.brunosong.tablelink.sync.application.port.out.ChangeCapture;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Failure;
import com.brunosong.tablelink.sync.domain.Sync;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
class FindSyncsService implements FindSyncs, SyncDetails {

    private final SyncRepository syncRepository;
    private final DatabaseCatalog databaseCatalog;
    private final ChangeCapture changeCapture;
    private final DatabaseConnections databaseConnections;


    @Override
    public List<Sync> findAll() {
        return syncRepository.findAll();
    }

    @Override
    public SyncDetail find(Long syncId) {
        Sync sync = syncRepository.findById(syncId)
                .orElseThrow(() -> new IllegalArgumentException("없는 동기화다: " + syncId));

        // 시작 전이면 커넥터도 슬롯도 없다
        CaptureStatus capture = sync.wasStarted()
                ? changeCapture.status(sync, databaseConnections.dataSource(sync.getSourceDatabaseId()))
                : null;

        // 실패 이유는 도메인에서 Failure 하나로 묶여 있다. 다른 모듈에는 풀어서 준다
        Failure failure = sync.getFailure();

        // 동기화에는 DB 번호만 있다. 이름은 database 모듈에서 읽는다
        return new SyncDetail(sync.getId(), sync.getStatus().name(),
                nameOf(databaseCatalog.sources(), sync.getSourceDatabaseId()), sync.getSourceTable(), sync.getSourceKeyColumn(),
                nameOf(databaseCatalog.targets(), sync.getTargetDatabaseId()), sync.getTargetTable(), sync.getTargetKeyColumn(),
                sync.getColumnMappings(), capture,
                failure == null ? null : failure.cause(),
                failure == null ? null : failure.detail(),
                failure == null ? null : failure.since());
    }

    private static String nameOf(List<DatabaseInfo> databases, Long id) {
        return databases.stream()
                .filter(database -> database.id().equals(id))
                .map(DatabaseInfo::name)
                .findFirst()
                .orElse("지워진 DB " + id);   // DB 를 지워도 화면은 열린다
    }
}
