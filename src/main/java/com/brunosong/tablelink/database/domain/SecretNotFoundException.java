package com.brunosong.tablelink.database.domain;

// 등록된 DB 의 비밀번호를 비밀 저장소에서 찾지 못했다 (파일을 지웠거나 다른 PC 로 옮김)
// 운영자가 다시 등록해서 고칠 수 있는 일이라, 앱 고장(500)과 나눠 409 로 보인다 (database.md 14장)
public class SecretNotFoundException extends RuntimeException {

    public SecretNotFoundException(String message) {
        super(message);
    }
}
