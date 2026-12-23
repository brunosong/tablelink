package com.brunosong.tablelink.sync;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.Optional;

// sync 가 다른 모듈에 공개하는 것 (들어오는 포트): 원본 테이블의 컬럼 매핑을 알려 준다
// 구현은 application 에 숨긴다. 다른 모듈은 이 interface 만 안다
@PrimaryPort
public interface SyncMappings {

    Optional<SyncMapping> findBySourceTable(String sourceTable);

    Optional<SyncMapping> findById(Long syncId);           // 반영: 토픽 이름의 동기화 id 로 찾는다 (ADR 0003)
}
