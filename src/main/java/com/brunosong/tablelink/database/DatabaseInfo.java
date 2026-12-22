package com.brunosong.tablelink.database;

// 다른 모듈에 보이는 등록된 DB 하나. 고르기 목록에 이름이 보이고, 고른 뒤 id 로 표를 읽는다
// defaultSchema: 이름만 쓴 표가 들어가는 스키마 (Postgres 는 public, MySQL 은 DB 이름)
public record DatabaseInfo(Long id, String name, String defaultSchema) {
}
