package com.brunosong.tablelink.apply;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Map;

// apply 가 다른 모듈에 공개하는 것 (들어오는 포트): 원본에 없는 행을 대상에서도 지운다 (다시 넣기, retry.md 6장)
// 키는 원본 컬럼 이름 → 숫자 값이다. 대상 컬럼 이름으로는 컬럼 매핑대로 바꿔 지운다
@PrimaryPort
public interface DeleteFromTarget {

    void delete(String sourceTable, Map<String, Long> key);   // 없는 행을 지워도 성공이다
}
