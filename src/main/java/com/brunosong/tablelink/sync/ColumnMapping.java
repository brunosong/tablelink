package com.brunosong.tablelink.sync;

// 컬럼 매핑 한 줄: 원본 컬럼 하나를 대상 컬럼 하나에 짝짓는다
// 모듈 맨 위 패키지에 두어 반영(apply)도 같은 타입으로 받는다
public record ColumnMapping(String sourceColumn, String targetColumn) {
}
