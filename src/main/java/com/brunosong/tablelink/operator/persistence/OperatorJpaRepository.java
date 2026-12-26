package com.brunosong.tablelink.operator.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data JPA. 어댑터(JpaOperatorRepository) 안에서만 쓴다
interface OperatorJpaRepository extends JpaRepository<OperatorJpaEntity, Long> {

    boolean existsByLoginId(String loginId);
}
