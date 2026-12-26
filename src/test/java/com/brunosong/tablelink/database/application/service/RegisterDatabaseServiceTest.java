package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.application.port.in.ProbeDatabase;
import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.database.application.port.out.SecretStore;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.ProbeResult;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RegisterDatabaseServiceTest {

    // 확인하는 것: 연결 시험에 실패하면 저장도, 비밀번호 쓰기도 하지 않는다
    // 검사를 지우거나 순서를 바꾸면 시험을 통과하지 못한 DB 가 등록되는 것을 잡는다
    @Test
    void 연결_시험에_실패하면_저장하지_않는다() {
        // 준비 : 진짜 DB, 파일 대신 가짜 셋을 끼운다. 포트 덕분에 Spring 없이 돈다
        FakeDatabaseRepository repository = new FakeDatabaseRepository();
        FakeSecretStore secretStore = new FakeSecretStore();
        RegisterDatabaseService service = new RegisterDatabaseService(
                new FailingProbe(), repository, secretStore);

        // 실행 + 확인 : 예외가 난다 (웹에서는 400)
        assertThrows(IllegalArgumentException.class, () ->
                service.register("운영 원본", DatabaseRole.SOURCE, DatabaseKind.POSTGRESQL,
                        "source-postgres", 15432, "source", "tablelink", "틀린 비밀번호", 1L));

        // 확인 : 저장소와 비밀 저장소는 한 번도 불리지 않았다
        assertTrue(repository.saved.isEmpty());
        assertTrue(secretStore.written.isEmpty());
    }

    // 가짜 연결 시험: 무엇을 넣든 접속에 실패한다
    static class FailingProbe implements ProbeDatabase {
        @Override
        public ProbeResult probe(String name, DatabaseRole role, DatabaseKind kind,
                                 String host, int port, String dbname, String username, String password) {
            return ProbeResult.cannotConnect("password authentication failed");
        }
    }

    // 가짜 저장소: 저장하라고 받은 DB 를 목록에 담기만 한다
    static class FakeDatabaseRepository implements DatabaseRepository {
        final List<Database> saved = new ArrayList<>();

        @Override
        public Database save(Database database) {
            saved.add(database);
            return database;
        }

        @Override
        public Optional<Database> findById(Long id) {
            return Optional.empty();   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public List<Database> findAll() {
            return saved;   // 이 테스트에서는 쓰지 않는다
        }
    }

    // 가짜 비밀 저장소: 비밀번호를 쓰라고 받은 DB id 를 목록에 담기만 한다
    static class FakeSecretStore implements SecretStore {
        final List<Long> written = new ArrayList<>();

        @Override
        public void putPassword(Long databaseId, String password) {
            written.add(databaseId);
        }

        @Override
        public String password(Long databaseId) {
            return null;   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public String connectReference(Long databaseId) {
            return null;   // 이 테스트에서는 쓰지 않는다
        }
    }
}