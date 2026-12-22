package com.brunosong.tablelink.sync.application.port.out;

import com.brunosong.tablelink.sync.domain.Sync;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.Optional;

// 동기화 저장소 (나가는 포트). 유스케이스는 "동기화를 모아 두는 곳"이 있다는 것만 안다
// JPA 인지 무엇인지는 persistence 어댑터가 정한다
@SecondaryPort
public interface SyncRepository {

    Sync save(Sync sync);   // 저장하고, id 가 매겨진 동기화를 돌려준다

    // 지금은 원본 테이블 하나에 동기화 하나다 (C 에서 동기화마다 토픽을 나누면 바뀐다)
    Optional<Sync> findBySourceTable(String sourceTable);

    // 대상 테이블 하나에는 동기화가 하나뿐이다 (불변식 3). 만들기 전에 이미 있는지 묻는다
    boolean existsByTargetTable(String targetTable);

    Optional<Sync> findById(Long id);

    void delete(Sync sync);

    List<Sync> findAll();   // id 순
}
