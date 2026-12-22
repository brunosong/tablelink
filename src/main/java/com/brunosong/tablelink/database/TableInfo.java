package com.brunosong.tablelink.database;

import java.util.List;

// 등록된 DB 의 테이블 하나: 컬럼 목록과 기본 키 컬럼. 기본 키가 없으면 primaryKey 가 비어 있다
public record TableInfo(String schema, String name, List<ColumnInfo> columns, List<String> primaryKey) {
}
