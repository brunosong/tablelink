package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.DatabaseAddress;
import com.brunosong.tablelink.database.DatabaseConnections;
import com.brunosong.tablelink.database.application.port.out.ConnectionFactory;
import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.database.application.port.out.SecretStore;
import com.brunosong.tablelink.database.domain.Database;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
class DatabaseConnectionsService implements DatabaseConnections {

    private final DatabaseRepository databaseRepository;
    private final SecretStore secretStore;
    private final ConnectionFactory connectionFactory;

    // 메시지마다 새로 만들면 연결 풀이 끝없이 생긴다. DB 번호마다 하나만 만들어 둔다
    private final Map<Long, DataSource> dataSources = new ConcurrentHashMap<>();

    DatabaseConnectionsService(DatabaseRepository databaseRepository, SecretStore secretStore,
                               ConnectionFactory connectionFactory) {
        this.databaseRepository = databaseRepository;
        this.secretStore = secretStore;
        this.connectionFactory = connectionFactory;
    }

    @Override
    public DataSource dataSource(Long databaseId) {
        return dataSources.computeIfAbsent(databaseId,
                id -> connectionFactory.create(find(id), secretStore.password(id)));
    }

    @Override
    public DatabaseAddress address(Long databaseId) {
        Database database = find(databaseId);
        return new DatabaseAddress(database.getHost(), database.getPort(), database.getDbname(),
                database.getUsername(), secretStore.connectReference(databaseId));
    }

    private Database find(Long id) {
        return databaseRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("등록된 DB 가 아니다: " + id));
    }
}
