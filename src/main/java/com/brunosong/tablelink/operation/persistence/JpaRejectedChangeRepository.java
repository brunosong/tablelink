package com.brunosong.tablelink.operation.persistence;

import com.brunosong.tablelink.operation.application.port.out.RejectedChangeRepository;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

// 나가는 포트 RejectedChangeRepository 를 JPA 로 구현한다
@Component
class JpaRejectedChangeRepository implements RejectedChangeRepository {

    private final RejectedChangeJpaRepository jpaRepository;

    JpaRejectedChangeRepository(RejectedChangeJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public void save(RejectedChange rejectedChange) {
        jpaRepository.save(RejectedChangeJpaEntity.from(rejectedChange));
    }

    @Override
    public List<RejectedChange> findAll() {
        return jpaRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(RejectedChangeJpaEntity::toDomain)
                .toList();
    }

    @Override
    public Optional<RejectedChange> findById(Long id) {
        return jpaRepository.findById(id)
                .map(RejectedChangeJpaEntity::toDomain);
    }
}
