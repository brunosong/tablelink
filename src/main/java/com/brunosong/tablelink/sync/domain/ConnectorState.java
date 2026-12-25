package com.brunosong.tablelink.sync.domain;

// Kafka Connect 가 알려 준 커넥터의 지금 상태 (값 객체)
// connector, task : RUNNING, UNASSIGNED, FAILED, PAUSED, RESTARTING 중 하나. task 가 아직 없으면 null
// trace : 커넥터나 task 가 FAILED 일 때 Connect 가 준 원문. 다른 때는 null
public record ConnectorState(String connector, String task, String trace) {
}
