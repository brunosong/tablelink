package com.brunosong.tablelink.sync;

import java.util.List;

// 동기화 하나 화면에 보일 것. 다른 모듈(operation)은 Sync 를 볼 수 없어서 값을 풀어서 준다
// captureStatus 는 시작 전이면 null 이다
public record SyncDetail(Long id, String status,
                         String sourceDatabaseName, String sourceTable, String sourceKeyColumn,
                         String targetDatabaseName, String targetTable, String targetKeyColumn,
                         List<ColumnMapping> columnMappings, CaptureStatus captureStatus) {
}
