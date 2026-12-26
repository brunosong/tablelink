package com.brunosong.tablelink.operator.application.port.in;

import com.brunosong.tablelink.operator.domain.Operator;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Optional;

// 유스케이스: 운영자 목록을 본다 (들어오는 포트)
@PrimaryPort
public interface FindOperators {

    List<Operator> findAll();   // id 순

    Optional<Operator> findByLoginId(String loginId);

    boolean existsAny();   // 한 명이라도 있나
}
