package com.brunosong.tablelink.database.persistence;

import com.brunosong.tablelink.database.application.port.out.DatabaseRepository;
import com.brunosong.tablelink.database.domain.Database;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// 나가는 포트 DatabaseRepository 를 JPA 로 구현한다. JPA 사정(엔티티)은 여기서 끝난다
@Component
class JpaDatabaseRepository implements DatabaseRepository {

    private final DatabaseJpaRepository jpaRepository;

    JpaDatabaseRepository(DatabaseJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public Database save(Database database) {
        return jpaRepository.save(DatabaseJpaEntity.from(database)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Database> findById(Long id) {
        return jpaRepository.findById(id).map(DatabaseJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Database> findAll() {
        return jpaRepository.findAll(Sort.by("id")).stream()
                .map(DatabaseJpaEntity::toDomain)
                .toList();
    }
}