package com.brunosong.tablelink.database;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

// database 가 다른 모듈에 공개하는 것 (들어오는 포트): 등록된 DB 목록과, 그 DB 의 테이블과 컬럼을 읽어 준다
// 있는 그대로 돌려준다. tablelink 가 만든 테이블(신호 테이블)를 빼는 것은 그 테이블을 만든 sync 가 한다 (database.md 11장)
@PrimaryPort
public interface DatabaseCatalog {

    List<DatabaseInfo> sources();   // 원본으로 등록된 DB, id 순

    List<DatabaseInfo> targets();   // 대상으로 등록된 DB, id 순

    // 등록된 DB 가 없으면 IllegalArgumentException, 지금 읽을 수 없으면(붙지 못함, 비밀번호 없음) CatalogUnavailableException
    List<TableInfo> tables(Long databaseId);
}