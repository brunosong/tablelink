package com.brunosong.tablelink.sync;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// sync 가 다른 모듈에 공개하는 것 (들어오는 포트): 동기화 하나를 화면에 보일 만큼 알려 준다
@PrimaryPort
public interface SyncDetails {

    SyncDetail find(Long syncId);   // 없으면 IllegalArgumentException
}
