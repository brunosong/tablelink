package com.brunosong.tablelink.apply;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// apply 가 다른 모듈에 공개하는 것 (들어오는 포트): 동기화 하나의 밀린 변경 수
// 반영 그룹이 어디까지 읽었는지는 apply 만 안다
@PrimaryPort
public interface ChangeBacklog {

    Backlog count(Long syncId);   // Kafka 에 와 있지만 반영이 아직 읽지 않은 변경 수
}
