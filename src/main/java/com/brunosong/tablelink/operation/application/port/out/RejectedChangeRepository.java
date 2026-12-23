package com.brunosong.tablelink.operation.application.port.out;

import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.Optional;

// 거절된 변경 저장소 (나가는 포트). 유스케이스는 "거절된 변경을 모아 두는 곳"이 있다는 것만 안다
@SecondaryPort
public interface RejectedChangeRepository {

    void save(RejectedChange rejectedChange);

    List<RejectedChange> findAll();   // 최근 것부터

    Optional<RejectedChange> findById(Long id);

    List<RejectedChange> findBySync(Long syncId);   // 이 동기화의 것만, 최근 것부터

}
