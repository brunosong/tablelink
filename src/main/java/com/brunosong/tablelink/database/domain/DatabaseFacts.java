package com.brunosong.tablelink.database.domain;

// 연결 시험에서 어댑터가 DB 에서 읽어 온 값. 통과·실패 판단은 Database.judge 가 한다
// 대상 MySQL 은 wal_level, 복제 권한이 없다. 그때는 null, false 를 넣는다 (대상은 보지 않는다)
public record DatabaseFacts(String walLevel, boolean replication, int readableTables) {
}
