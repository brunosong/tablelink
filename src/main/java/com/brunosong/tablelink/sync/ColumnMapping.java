package com.brunosong.tablelink.sync;

import jakarta.persistence.Embeddable;

// 칸 매핑 한 줄: 원본 칸 하나를 대상 칸 하나에 짝짓는다
// 모듈 맨 위 패키지에 두어 반영(apply)도 같은 타입으로 받는다
@Embeddable
public record ColumnMapping(String sourceColumn, String targetColumn) {
}
