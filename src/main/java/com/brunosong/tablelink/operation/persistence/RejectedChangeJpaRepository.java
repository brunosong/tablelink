package com.brunosong.tablelink.operation.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// Spring Data JPA. 어댑터(JpaRejectedChangeRepository) 안에서만 쓴다
interface RejectedChangeJpaRepository extends JpaRepository<RejectedChangeJpaEntity, Long> {

    List<RejectedChangeJpaEntity> findByTopicStartingWithOrderByIdDesc(String topicPrefix);
}
