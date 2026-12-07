package com.brunosong.tablelink.sync.domain;

import jakarta.persistence.Embeddable;

// 칸 매핑 한 줄: 원본 칸 하나를 대상 칸 하나에 짝짓는다
@Embeddable
public record ColumnMapping(String sourceColumn, String targetColumn) {
}
