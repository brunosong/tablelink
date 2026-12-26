package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.application.port.in.ProbeDatabase;
import com.brunosong.tablelink.database.application.port.in.RegisterDatabase;
import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.database.application.port.out.SecretStore;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.ProbeResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.stream.Collectors;

@Service
class RegisterDatabaseService implements RegisterDatabase {

    private final ProbeDatabase probeDatabase;
    private final DatabaseRepository databaseRepository;
    private final SecretStore secretStore;

    RegisterDatabaseService(ProbeDatabase probeDatabase, DatabaseRepository databaseRepository,
                            SecretStore secretStore) {
        this.probeDatabase = probeDatabase;
        this.databaseRepository = databaseRepository;
        this.secretStore = secretStore;
    }

    @Override
    @Transactional   // 비밀번호 쓰기가 실패하면 저장도 되돌린다
    public Database register(String name, DatabaseRole role, DatabaseKind kind,
                             String host, int port, String dbname, String username, String password,
                             Long operatorId) {
        // 1. 연결 시험. 하나라도 실패하면 저장하지 않는다
        ProbeResult result = probeDatabase.probe(name, role, kind, host, port, dbname, username, password);
        if (!result.passed()) {
            String failed = result.checks().stream()
                    .filter(check -> !check.passed())
                    .map(check -> check.item().name())
                    .collect(Collectors.joining(", "));
            throw new IllegalArgumentException("연결 시험을 통과하지 못했다: " + failed);
        }

        // 2. 저장해야 id 가 생긴다. 비밀번호 파일 이름에 id 가 들어가서 저장이 먼저다
        Database saved = databaseRepository.save(Database.register(name, role, kind, host, port, dbname, username,
                operatorId, Instant.now()));

        // 3. 비밀번호는 앱 DB 밖, 비밀 저장소에 둔다 (database.md 7장)
        secretStore.putPassword(saved.getId(), password);
        return saved;
    }
}
