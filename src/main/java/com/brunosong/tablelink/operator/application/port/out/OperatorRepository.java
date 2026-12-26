package com.brunosong.tablelink.operator.application.port.out;

import com.brunosong.tablelink.operator.domain.Operator;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

// 운영자 저장소 (나가는 포트)
@SecondaryPort
public interface OperatorRepository {

    Operator save(Operator operator);   // 저장하고, id 가 매겨진 운영자를 돌려준다

    boolean existsByLoginId(String loginId);

    List<Operator> findAll();   // id 순
}
