package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.database.ColumnInfo;
import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.DatabaseInfo;
import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CreateSyncServiceTest {

    // 확인하는 것: 같은 대상 테이블로 두 번째 동기화를 만들면 막고, 저장하지 않는다 (불변식 3)
    @Test
    void 같은_대상_테이블로는_두_번_만들_수_없다() {
        // 준비 : DB 대신 메모리에 담는 가짜 저장소를 끼운다. 포트 덕분에 Spring, DB 없이 돈다
        FakeSyncRepository repository = new FakeSyncRepository();
        CreateSyncService service = new CreateSyncService(repository, new FakeDatabaseCatalog());
        List<ColumnMapping> columnMappings = List.of(new ColumnMapping("id", "item_id"));

        // 실행 : 첫 번째는 만들어진다.
        service.create(3L, "public.product", 6L, "public.item", columnMappings);

        // 확인 : 두 번째는 예외가 나고, 저장된 것은 여전히 하나다
        assertThrows(IllegalArgumentException.class,
                () -> service.create(3L, "public.product", 6L, "public.item", columnMappings));
        assertEquals(1, repository.saved.size());
    }

    // 가짜 카탈로그: 원본 3 에 product(id), 대상 6 에 item(item_id) 하나씩 있다
    static class FakeDatabaseCatalog implements DatabaseCatalog {

        @Override
        public List<DatabaseInfo> sources() {
            return List.of(new DatabaseInfo(3L, "운영 원본", "public"));
        }

        @Override
        public List<DatabaseInfo> targets() {
            return List.of(new DatabaseInfo(6L, "분석 대상", "public"));
        }

        @Override
        public List<TableInfo> tables(Long databaseId) {
            if (databaseId == 3L) {
                return List.of(new TableInfo("public", "product",
                        List.of(new ColumnInfo("id", "bigint", false)), List.of("id")));
            }
            return List.of(new TableInfo("public", "item",
                    List.of(new ColumnInfo("item_id", "bigint", false)), List.of("item_id")));
        }
    }

    // 가짜 저장소: 저장한 동기화를 목록에 담기만 한다
    static class FakeSyncRepository implements SyncRepository {
        final List<Sync> saved = new ArrayList<>();

        @Override
        public Sync save(Sync sync) {
            saved.add(sync);
            return sync;
        }

        @Override
        public Optional<Sync> findBySourceTable(String sourceTable) {
            return Optional.empty();   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public Optional<Sync> findById(Long id) {
            return Optional.empty();   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public List<Sync> findAll() {
            return saved;   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public void delete(Sync sync) {
            saved.remove(sync);   // 이 테스트에서는 쓰지 않는다
        }

        @Override
        public boolean existsByTargetTable(String targetTable) {
            return saved.stream().anyMatch(s -> s.getTargetTable().equals(targetTable));
        }
    }
}
