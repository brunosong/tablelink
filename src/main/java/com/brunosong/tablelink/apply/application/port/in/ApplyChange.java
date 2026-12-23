package com.brunosong.tablelink.apply.application.port.in;

import com.brunosong.tablelink.apply.domain.Change;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 변경 하나를 대상에 반영한다 (들어오는 포트)
@PrimaryPort
public interface ApplyChange {

    void apply(Long syncId, String sourceTable, Change change);   // 어느 동기화의 변경인지는 토픽이, 어느 테이블인지는 메시지가 알려 준다
}
