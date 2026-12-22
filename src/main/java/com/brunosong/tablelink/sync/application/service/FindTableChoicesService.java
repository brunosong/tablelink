package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.database.CatalogUnavailableException;
import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.DatabaseInfo;
import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.sync.application.port.in.FindTableChoices;
import com.brunosong.tablelink.sync.application.port.in.TableChoices;
import com.brunosong.tablelink.sync.application.port.in.TableChoices.TableChoice;
import com.brunosong.tablelink.sync.application.port.in.TableChoices.TableList;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.TableRules;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
class FindTableChoicesService implements FindTableChoices {

    private final DatabaseCatalog databaseCatalog;   // database 가 공개한 창구
    private final SyncRepository syncRepository;

    FindTableChoicesService(DatabaseCatalog databaseCatalog, SyncRepository syncRepository) {
        this.databaseCatalog = databaseCatalog;
        this.syncRepository = syncRepository;
    }

    @Override
    public TableChoices find(Long sourceDatabaseId, Long targetDatabaseId) {
        List<DatabaseInfo> sources = databaseCatalog.sources();
        List<DatabaseInfo> targets = databaseCatalog.targets();
        return new TableChoices(sources, targets,
                sourceDatabaseId == null ? TableList.NOT_PICKED : sourceTables(pick(sources, sourceDatabaseId)),
                targetDatabaseId == null ? TableList.NOT_PICKED : targetTables(pick(targets, targetDatabaseId)));
    }

    // 원본: 신호 테이블은 숨기고, 나머지는 못 쓰는 이유를 붙인다
    private TableList sourceTables(DatabaseInfo database) {
        try {
            List<TableChoice> choices = databaseCatalog.tables(database.id()).stream()
                    .filter(table -> !TableRules.isSignalTable(table.name()))
                    .map(table -> new TableChoice(table, TableRules.whyNotSource(table.primaryKey()).orElse(null)))
                    .toList();
            return new TableList(choices, null);
        } catch (CatalogUnavailableException e) {
            return new TableList(List.of(), e.getMessage());   // 이쪽만 못 읽었다. 다른 쪽은 계속 고른다
        }
    }

    // 대상: 테이블 하나만 보는 규칙(TableRules) 다음에, 다른 동기화를 봐야 하는 불변식 3 을 본다
    private TableList targetTables(DatabaseInfo database) {
        try {
            List<TableChoice> choices = databaseCatalog.tables(database.id()).stream()
                    .map(table -> new TableChoice(table, whyNotTarget(table, database.defaultSchema()).orElse(null)))
                    .toList();
            return new TableList(choices, null);
        } catch (CatalogUnavailableException e) {
            return new TableList(List.of(), e.getMessage());
        }
    }

    private Optional<String> whyNotTarget(TableInfo table, String defaultSchema) {
        return TableRules.whyNotTarget(table.schema(), defaultSchema, table.primaryKey())
                .or(() -> syncRepository.existsByTargetTable(table.name())
                        ? Optional.of("이미 동기화가 있는 테이블이다")
                        : Optional.empty());
    }

    // 원본 목록에서 대상 id 를 고르는 식의 잘못된 요청을 막는다
    private static DatabaseInfo pick(List<DatabaseInfo> databases, Long id) {
        return databases.stream()
                .filter(database -> database.id().equals(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("고를 수 있는 DB 가 아니다: " + id));
    }
}
