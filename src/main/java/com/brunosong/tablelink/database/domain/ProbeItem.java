package com.brunosong.tablelink.database.domain;

// 연결 시험에서 보는 것
public enum ProbeItem {
    CONNECT,      // 접속
    WAL_LEVEL,    // 원본만: wal_level = logical
    REPLICATION,  // 원본만: 복제 권한
    TABLES        // 읽을 수 있는 테이블이 있나
}
