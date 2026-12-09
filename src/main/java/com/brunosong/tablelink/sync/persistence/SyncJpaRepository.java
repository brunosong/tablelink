package com.brunosong.tablelink.sync.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Spring Data JPA. 어댑터(JpaSyncRepository) 안에서만 쓴다
interface SyncJpaRepository extends JpaRepository<SyncJpaEntity, Long> {

    Optional<SyncJpaEntity> findBySourceTable(String sourceTable);

    boolean existsByTargetTable(String targetTable);
}
