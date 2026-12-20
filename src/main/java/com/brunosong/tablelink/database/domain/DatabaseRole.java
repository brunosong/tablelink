package com.brunosong.tablelink.database.domain;

// 등록된 DB 를 무엇으로 쓰나. 원본은 변경을 잡아야 하고, 대상은 쓸 수 있으면 된다
public enum DatabaseRole {
    SOURCE,
    TARGET
}