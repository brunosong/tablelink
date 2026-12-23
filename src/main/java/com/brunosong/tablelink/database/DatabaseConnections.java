package com.brunosong.tablelink.database;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import javax.sql.DataSource;

// database 가 다른 모듈에 공개하는 것: 등록된 DB 의 연결을 빌려준다. 비밀번호는 밖으로 내주지 않는다 (picked-db.md 4장)
@PrimaryPort
public interface DatabaseConnections {

    DataSource dataSource(Long databaseId);   // DB 마다 한 번 만들어 두고 다시 빌려준다
}
