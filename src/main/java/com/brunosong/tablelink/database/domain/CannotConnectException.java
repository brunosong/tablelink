package com.brunosong.tablelink.database.domain;

// DB 에 붙지 못했다 (주소, 사용자, 비밀번호, 방화벽). 연결 시험에서 예외로 오는 것은 이것뿐이다 (D-2a)
public class CannotConnectException extends RuntimeException {

    public CannotConnectException(String message, Throwable cause) {
        super(message, cause);
    }
}
