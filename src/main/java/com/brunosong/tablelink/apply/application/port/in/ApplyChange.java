package com.brunosong.tablelink.apply.application.port.in;

import com.brunosong.tablelink.apply.domain.Change;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 변경 하나를 대상에 반영한다 (들어오는 포트)
@PrimaryPort
public interface ApplyChange {

    void apply(String sourceTable, Change change);   // 어느 원본 테이블의 변경인지 알아야 컬럼 매핑을 찾는다
}
