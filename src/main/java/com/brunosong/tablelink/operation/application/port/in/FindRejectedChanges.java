package com.brunosong.tablelink.operation.application.port.in;

import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Optional;

// 유스케이스: 거절된 변경 목록을 본다 (들어오는 포트)
@PrimaryPort
public interface FindRejectedChanges {

    List<RejectedChange> findAll();   // 최근 것부터

    Optional<RejectedChange> findById(Long id);   // 없으면 빈 값. 없는 번호를 어떻게 보일지는 부르는 쪽이 정한다
}