package com.brunosong.tablelink.sync.persistence;

import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// 나가는 포트 SyncRepository 를 JPA 로 구현한다. JPA 사정(엔티티, lazy)은 여기서 끝난다
@Component
class JpaSyncRepository implements SyncRepository {

    private final SyncJpaRepository jpaRepository;

    JpaSyncRepository(SyncJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public Sync save(Sync sync) {
        return jpaRepository.save(SyncJpaEntity.from(sync)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)   // 컬럼 매핑 목록(lazy)을 도메인으로 옮겨 담을 때까지 연결을 열어 둔다
    public Optional<Sync> findBySourceTable(String sourceTable) {
        return jpaRepository.findBySourceTable(sourceTable).map(SyncJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByTargetTable(String targetTable) {
        return jpaRepository.existsByTargetTable(targetTable);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Sync> findById(Long id) {
        return jpaRepository.findById(id).map(SyncJpaEntity::toDomain);
    }

    @Override
    @Transactional
    public void delete(Sync sync) {
        jpaRepository.deleteById(sync.getId());   // 컬럼 매핑(sync_column_mapping)도 함께 지워진다
    }

    @Override
    @Transactional(readOnly = true)   // 컬럼 매핑 목록(lazy)을 도메인으로 옮길 때까지 연결을 잇는다
    public List<Sync> findAll() {
        return jpaRepository.findAll(Sort.by("id")).stream()
                .map(SyncJpaEntity::toDomain)
                .toList();
    }
}
