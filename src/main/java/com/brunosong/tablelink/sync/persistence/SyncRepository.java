package com.brunosong.tablelink.sync.persistence;

import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

// Spring Data 는 스프링이라 domain 에 두지 않는다
public interface SyncRepository extends JpaRepository<Sync, Long> {

    // 원본 표로 동기화를 찾는다. 지금은 원본 표 하나에 동기화 하나다 (C 에서 동기화마다 토픽을 나누면 바뀐다)
    Optional<Sync> findBySourceTable(String sourceTable);

}
