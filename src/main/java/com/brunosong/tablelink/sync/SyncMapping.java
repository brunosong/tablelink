package com.brunosong.tablelink.sync;

import java.util.List;

// 반영이 변경 하나를 대상에 쓸 때 필요한 것: 어느 원본 테이블의 동기화인지, 어느 테이블에, 어느 컬럼이 기본 키이고, 컬럼을 어떻게 짝짓나
public record SyncMapping(Long targetDatabaseId, String sourceTable, String targetTable, String targetKeyColumn,
                          List<ColumnMapping> columnMappings) {
}
