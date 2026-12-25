package com.brunosong.tablelink.sync.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 따라가는 중인 동기화마다 커넥터를 보고, 멈췄으면 실패로 바꾼다 (들어오는 포트)
// 스케줄러가 부른다 (docs/system/capture-failure.md F-4)
@PrimaryPort
public interface CheckCaptures {

    void checkAll();
}
