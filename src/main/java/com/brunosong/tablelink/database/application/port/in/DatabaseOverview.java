package com.brunosong.tablelink.database.application.port.in;

import com.brunosong.tablelink.database.domain.Database;

// 목록의 한 줄: 등록된 DB 와 등록한 운영자의 이름. 로그인이 생기기 전에 등록한 DB 는 이름이 null 이다
public record DatabaseOverview(Database database, String registeredByName) {
}
