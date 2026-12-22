package com.brunosong.tablelink.database;

// 다른 모듈에 보이는 등록된 DB 하나. 고르기 목록에 이름만 보여서 id 와 이름만 준다
public record DatabaseInfo(Long id, String name) {
}
