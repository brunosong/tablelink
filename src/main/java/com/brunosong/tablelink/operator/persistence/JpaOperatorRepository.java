package com.brunosong.tablelink.operator.persistence;

import com.brunosong.tablelink.operator.application.port.out.OperatorRepository;
import com.brunosong.tablelink.operator.domain.Operator;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// 나가는 포트 OperatorRepository 를 JPA 로 구현한다
@Component
class JpaOperatorRepository implements OperatorRepository {

    private final OperatorJpaRepository jpaRepository;

    JpaOperatorRepository(OperatorJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional
    public Operator save(Operator operator) {
        return jpaRepository.save(OperatorJpaEntity.from(operator)).toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByLoginId(String loginId) {
        return jpaRepository.existsByLoginId(loginId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Operator> findByLoginId(String loginId) {
        return jpaRepository.findByLoginId(loginId).map(OperatorJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsAny() {
        return jpaRepository.count() > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Operator> findAll() {
        return jpaRepository.findAll(Sort.by("id")).stream()
                .map(OperatorJpaEntity::toDomain)
                .toList();
    }
}
