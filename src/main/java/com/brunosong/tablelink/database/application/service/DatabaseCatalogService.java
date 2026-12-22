package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.CatalogUnavailableException;
import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.DatabaseInfo;
import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.database.application.port.out.CatalogReader;
import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.database.application.port.out.SecretStore;
import com.brunosong.tablelink.database.domain.CannotConnectException;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.SecretNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
class DatabaseCatalogService implements DatabaseCatalog {

    private final DatabaseRepository databaseRepository;
    private final SecretStore secretStore;
    private final CatalogReader catalogReader;

    DatabaseCatalogService(DatabaseRepository databaseRepository, SecretStore secretStore,
                           CatalogReader catalogReader) {
        this.databaseRepository = databaseRepository;
        this.secretStore = secretStore;
        this.catalogReader = catalogReader;
    }

    @Override
    public List<DatabaseInfo> sources() {
        return databasesOf(DatabaseRole.SOURCE);
    }

    @Override
    public List<DatabaseInfo> targets() {
        return databasesOf(DatabaseRole.TARGET);
    }

    @Override
    public List<TableInfo> tables(Long databaseId) {
        Database database = databaseRepository.findById(databaseId)
                .orElseThrow(() -> new IllegalArgumentException("등록된 DB 가 없다: " + databaseId));
        try {
            return catalogReader.read(database, secretStore.password(databaseId));
        } catch (SecretNotFoundException | CannotConnectException e) {
            // 안쪽 실패 둘을 밖에 보이는 하나로 바꾼다. 다른 모듈은 database 안쪽 예외를 모른다
            throw new CatalogUnavailableException(e.getMessage(), e);
        }
    }

    // 등록된 DB 는 많지 않아 모두 읽고 역할로 거른다
    private List<DatabaseInfo> databasesOf(DatabaseRole role) {
        return databaseRepository.findAll().stream()
                .filter(database -> database.getRole() == role)
                .map(database -> new DatabaseInfo(database.getId(), database.getName(), database.defaultSchema()))
                .toList();
    }
}
