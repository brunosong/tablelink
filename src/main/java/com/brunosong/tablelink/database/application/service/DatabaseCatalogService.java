package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.database.application.port.out.CatalogReader;
import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.database.application.port.out.SecretStore;
import com.brunosong.tablelink.database.domain.Database;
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
    public List<TableInfo> tables(Long databaseId) {
        Database database = databaseRepository.findById(databaseId)
                .orElseThrow(() -> new IllegalArgumentException("등록된 DB 가 없다: " + databaseId));
        return catalogReader.read(database, secretStore.password(databaseId));   // 비밀번호 파일이 없으면 여기서 예외
    }
}
