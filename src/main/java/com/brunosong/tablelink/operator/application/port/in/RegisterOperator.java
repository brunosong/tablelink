package com.brunosong.tablelink.operator.application.port.in;

import com.brunosong.tablelink.operator.domain.Operator;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 운영자를 등록한다 (들어오는 포트)
@PrimaryPort
public interface RegisterOperator {

    Operator register(String name, String loginId, String password);
}
