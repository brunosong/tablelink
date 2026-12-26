package com.brunosong.tablelink.operator;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Map;

// 다른 모듈에 공개하는 포트: 운영자 번호를 화면에 보일 이름으로 바꿀 때 쓴다
@PrimaryPort
public interface OperatorNames {

    Map<Long, String> findAll();   // 운영자 번호 → 이름
}
