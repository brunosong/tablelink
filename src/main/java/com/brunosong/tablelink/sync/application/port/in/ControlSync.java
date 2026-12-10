package com.brunosong.tablelink.sync.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 동기화를 시작하고, 멈추고, 다시 시작한다 (들어오는 포트)
@PrimaryPort
public interface ControlSync {

    void start(Long syncId);

    void pause(Long syncId);

    void resume(Long syncId);

    void delete(Long syncId);
}
