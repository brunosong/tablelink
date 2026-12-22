package com.brunosong.tablelink.database;

// 테이블의 컬럼 하나. type 은 DB 가 주는 글자 그대로다 (예: bigint, character varying)
public record ColumnInfo(String name, String type, boolean nullable) {
}
