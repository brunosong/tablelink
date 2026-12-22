package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.database.ColumnInfo;
import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.DatabaseInfo;
import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.port.in.CreateSync;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
import com.brunosong.tablelink.sync.domain.TableRules;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
class CreateSyncService implements CreateSync {

    private final SyncRepository syncRepository;
    private final DatabaseCatalog databaseCatalog;

    CreateSyncService(SyncRepository syncRepository, DatabaseCatalog databaseCatalog) {
        this.syncRepository = syncRepository;
        this.databaseCatalog = databaseCatalog;
    }

    @Override
    @Transactional
    public Sync create(Long sourceDatabaseId, String sourceTable, Long targetDatabaseId, String targetTable,
                       List<ColumnMapping> columnMappings) {
        // 화면을 믿지 않고 고른 DB 의 테이블을 다시 읽는다 (화면을 거치지 않은 요청, 본 뒤에 바뀐 테이블)
        pick(databaseCatalog.sources(), sourceDatabaseId);
        DatabaseInfo targetDatabase = pick(databaseCatalog.targets(), targetDatabaseId);
        TableInfo source = find(databaseCatalog.tables(sourceDatabaseId), sourceTable);
        TableInfo target = find(databaseCatalog.tables(targetDatabaseId), targetTable);

        // 테이블과 컬럼 매핑만 보면 아는 규칙은 도메인(TableRules)이 정한다
        if (TableRules.isSignalTable(source.name())) {
            throw new IllegalArgumentException("tablelink 가 쓰는 테이블이다: " + sourceTable);
        }
        TableRules.whyNotSource(source.primaryKey()).ifPresent(CreateSyncService::reject);
        TableRules.whyNotTarget(target.schema(), targetDatabase.defaultSchema(), target.primaryKey())
                .ifPresent(CreateSyncService::reject);
        TableRules.whyMappingsDoNotFit(names(source), names(target), notNullNames(target), columnMappings)
                .ifPresent(CreateSyncService::reject);

        // 여러 동기화를 봐야 하는 규칙이라 유스케이스가 본다 (불변식 3)
        if (syncRepository.existsByTargetTable(target.name())) {
            throw new IllegalArgumentException("대상 테이블 " + target.name() + " 에는 이미 동기화가 있다");
        }

        // 한 동기화 안의 규칙(불변식 2, 이름 모양)은 Sync 가 본다. 키 컬럼은 DB 가 준 값이다 (한 컬럼만, T-2c)
        // 대상은 이름만 저장한다 (T-2b)
        Sync sync = new Sync(sourceDatabaseId, sourceTable, source.primaryKey().getFirst(),
                targetDatabaseId, target.name(), target.primaryKey().getFirst(), columnMappings);
        return syncRepository.save(sync);
    }

    private static void reject(String reason) {
        throw new IllegalArgumentException(reason);
    }

    private static DatabaseInfo pick(List<DatabaseInfo> databases, Long id) {
        return databases.stream()
                .filter(database -> database.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("고를 수 있는 DB 가 아니다: " + id));
    }

    // "스키마.이름" 으로 찾는다
    private static TableInfo find(List<TableInfo> tables, String key) {
        return tables.stream()
                .filter(table -> (table.schema() + "." + table.name()).equals(key))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("테이블이 없다: " + key));
    }

    private static List<String> names(TableInfo table) {
        return table.columns().stream().map(ColumnInfo::name).toList();
    }

    private static List<String> notNullNames(TableInfo table) {
        return table.columns().stream().filter(column -> !column.nullable()).map(ColumnInfo::name).toList();
    }
}
