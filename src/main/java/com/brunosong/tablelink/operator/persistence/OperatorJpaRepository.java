package com.brunosong.tablelink.operator.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Spring Data JPA. 어댑터(JpaOperatorRepository) 안에서만 쓴다
interface OperatorJpaRepository extends JpaRepository<OperatorJpaEntity, Long> {

    boolean existsByLoginId(String loginId);

    Optional<OperatorJpaEntity> findByLoginId(String loginId);
}
