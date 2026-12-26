package com.brunosong.tablelink.operator.domain;

import java.time.Instant;

// 운영자: tablelink 를 쓰는 사람 하나 (애그리거트). 비밀번호는 해시만 안다
public class Operator {

    private static final int MIN_PASSWORD_LENGTH = 8;

    private Long id;                     // 저장해야 생긴다
    private final String name;           // 화면에 "등록한 사람"으로 보일 이름
    private final String loginId;
    private final String passwordHash;
    private final Instant registeredAt;

    public Operator(String name, String loginId, String passwordHash, Instant registeredAt) {
        if (name == null || name.isBlank() || name.length() > 50) {
            throw new IllegalArgumentException("이름은 1자에서 50자까지 넣는다");
        }
        // 대문자를 받으면 Kim 과 kim 이 다른 사람이 된다
        if (loginId == null || !loginId.matches("[a-z0-9_]{1,50}")) {
            throw new IllegalArgumentException("로그인 아이디는 영어 소문자, 숫자, _ 로 50자까지 넣는다");
        }
        this.name = name;
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.registeredAt = registeredAt;
    }

    // 저장소에서 다시 꺼낼 때 쓴다
    public static Operator restore(Long id, String name, String loginId, String passwordHash, Instant registeredAt) {
        Operator operator = new Operator(name, loginId, passwordHash, registeredAt);
        operator.id = id;
        return operator;
    }

    // 해시로 바꾸면 길이를 알 수 없어서, 바꾸기 전에 원문으로 검사한다
    public static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("비밀번호는 " + MIN_PASSWORD_LENGTH + "자 이상 넣는다");
        }
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getLoginId() { return loginId; }
    public String getPasswordHash() { return passwordHash; }
    public Instant getRegisteredAt() { return registeredAt; }
}
