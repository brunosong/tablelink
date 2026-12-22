package com.brunosong.tablelink.sync.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 동기화를 만들 때 고를 수 있는 DB 와 표를 모은다 (들어오는 포트)
@PrimaryPort
public interface FindTableChoices {

    // 아직 고르지 않은 DB 는 null. 고른 DB 의 표만 읽는다
    TableChoices find(Long sourceDatabaseId, Long targetDatabaseId);
}
