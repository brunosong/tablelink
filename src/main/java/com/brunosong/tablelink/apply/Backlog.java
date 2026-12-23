package com.brunosong.tablelink.apply;

// 동기화 하나의 밀린 변경 수. 읽지 못하면 failure 에 이유가 있다. 화면은 이 카드만 오류로 보인다
public record Backlog(long count, String failure) {

    public static Backlog of(long count) {
        return new Backlog(count, null);
    }

    public static Backlog unreadable(String failure) {
        return new Backlog(0, failure);
    }
}
