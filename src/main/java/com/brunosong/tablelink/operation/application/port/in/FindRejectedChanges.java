package com.brunosong.tablelink.operation.application.port.in;

import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

// 유스케이스: 거절된 변경 목록을 본다 (들어오는 포트)
@PrimaryPort
public interface FindRejectedChanges {

    List<RejectedChange> findAll();   // 최근 것부터
}