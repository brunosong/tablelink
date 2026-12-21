package com.brunosong.tablelink.database.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

// Spring Data JPA. 어댑터(JpaDatabaseRepository) 안에서만 쓴다
interface DatabaseJpaRepository extends JpaRepository<DatabaseJpaEntity, Long> {
}
