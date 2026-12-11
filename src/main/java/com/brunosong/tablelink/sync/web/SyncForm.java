package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.sync.ColumnMapping;

import java.util.ArrayList;
import java.util.List;

// 만들기 화면의 폼 값. 짝 줄마다 원본 칸·대상 칸이 같은 순서로 오고, keyRow 는 기본 키로 고른 줄 번호다
// 실패하면 이 값을 그대로 다시 그려 입력을 잃지 않게 한다
record SyncForm(String sourceTable, String targetTable,
                List<String> sourceColumn, List<String> targetColumn, Integer keyRow) {

    // 처음 열 때: 빈 짝 한 줄, 첫 줄이 기본 키
    static SyncForm empty() {
        return new SyncForm("", "", List.of(""), List.of(""), 0);
    }

    List<ColumnMapping> columnMappings() {
        List<ColumnMapping> mappings = new ArrayList<>();
        for (int i = 0; i < sourceColumn.size(); i++) {
            mappings.add(new ColumnMapping(sourceColumn.get(i), targetColumn.get(i)));
        }
        return mappings;
    }

    // 기본 키는 짝 중에서만 고른다. 고른 줄의 대상 칸이 대상 기본 키 칸이다 (불변식 2를 화면이 먼저 지킨다)
    String targetKeyColumn() {
        return keyRow == null ? null : targetColumn.get(keyRow);
    }
}
