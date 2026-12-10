package com.brunosong.tablelink.sync.application;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 동기화를 시작한다 (들어오는 포트)
@PrimaryPort
public interface StartSync {

    void start(Long syncId);
}
