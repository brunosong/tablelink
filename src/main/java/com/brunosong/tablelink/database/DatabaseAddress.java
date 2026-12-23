package com.brunosong.tablelink.database;

// 다른 모듈에 보이는 등록된 DB 의 주소. Kafka Connect 의 커넥터 설정에 쓴다 (picked-db.md)
// 비밀번호는 담지 않는다. passwordReference 는 Connect 가 비밀 파일에서 읽게 하는 글자다 (예: ${file:/secrets/db-3.properties:password})
public record DatabaseAddress(String host, int port, String dbname, String username, String passwordReference) {
}
