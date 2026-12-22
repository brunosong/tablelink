package com.brunosong.tablelink.database;

// 등록된 DB 의 테이블을 지금은 읽을 수 없다 (붙지 못하거나 비밀번호를 찾지 못함). 메시지가 이유다
// 운영자가 DB 를 켜거나 다시 등록해서 고칠 수 있는 일이다. 앱 고장(질의 실패)은 이것이 아니다
public class CatalogUnavailableException extends RuntimeException {

    public CatalogUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
