package com.brunosong.tablelink.operation.persistence;

import com.brunosong.tablelink.operation.application.port.out.RejectedChangeRepository;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.stereotype.Component;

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
}
