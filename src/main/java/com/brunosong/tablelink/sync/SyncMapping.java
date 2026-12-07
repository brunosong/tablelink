package com.brunosong.tablelink.sync;

import java.util.List;

// 반영이 변경 하나를 대상에 쓸 때 필요한 것: 어느 표에, 어느 칸이 기본 키이고, 칸을 어떻게 짝짓나
public record SyncMapping(String targetTable, String targetKeyColumn, List<ColumnMapping> columnMappings) {
}
