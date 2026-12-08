package com.brunosong.tablelink.apply.domain;

// 행의 값 때문에 대상이 변경을 받지 않았다 (제약 위반 등). 다시 해도 같으므로 거절로 남긴다
// 대상이 꺼진 것 같은 연결 문제는 이것이 아니다
public class RejectedByTargetException extends RuntimeException {

    public RejectedByTargetException(String message, Throwable cause) {
        super(message, cause);
    }
}
