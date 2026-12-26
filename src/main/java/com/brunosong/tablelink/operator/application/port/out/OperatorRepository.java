package com.brunosong.tablelink.operator.application.port.out;

import com.brunosong.tablelink.operator.domain.Operator;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;
import java.util.Optional;

// 운영자 저장소 (나가는 포트)
@SecondaryPort
public interface OperatorRepository {

    Operator save(Operator operator);   // 저장하고, id 가 매겨진 운영자를 돌려준다

    boolean existsByLoginId(String loginId);

    Optional<Operator> findByLoginId(String loginId);

    boolean existsAny();   // 한 명이라도 있나

    List<Operator> findAll();   // id 순
}
