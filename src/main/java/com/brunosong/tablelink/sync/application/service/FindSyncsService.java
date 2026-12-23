package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.DatabaseInfo;
import com.brunosong.tablelink.sync.application.port.in.FindSyncs;
import com.brunosong.tablelink.sync.application.port.in.SyncDetail;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
class FindSyncsService implements FindSyncs {

    private final SyncRepository syncRepository;
    private final DatabaseCatalog databaseCatalog;

    @Override
    public List<Sync> findAll() {
        return syncRepository.findAll();
    }

    @Override
    public SyncDetail find(Long syncId) {
        Sync sync = syncRepository.findById(syncId)
                .orElseThrow(() -> new IllegalArgumentException("없는 동기화다: " + syncId));

        // 동기화에는 DB 번호만 있다. 이름은 database 모듈에서 읽는다
        return new SyncDetail(sync,
                nameOf(databaseCatalog.sources(), sync.getSourceDatabaseId()),
                nameOf(databaseCatalog.targets(), sync.getTargetDatabaseId()));
    }

    private static String nameOf(List<DatabaseInfo> databases, Long id) {
        return databases.stream()
                .filter(database -> database.id().equals(id))
                .map(DatabaseInfo::name)
                .findFirst()
                .orElse("지워진 DB " + id);   // DB 를 지워도 화면은 열린다
    }
}
