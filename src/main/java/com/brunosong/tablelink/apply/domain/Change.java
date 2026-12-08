package com.brunosong.tablelink.apply.domain;

import java.util.Map;

// 원본 표 행 하나의 변경. 대상에 "있게 하거나(UPSERT)" "없게 하거나(DELETE)" 둘 중 하나다
// key, row 는 칸 이름 → 값. DELETE 에는 row 가 없다
public record Change(Kind kind, Map<String, Object> key, Map<String, Object> row) {

    public enum Kind { UPSERT, DELETE }

    public static Change upsert(Map<String, Object> key, Map<String, Object> row) {
        return new Change(Kind.UPSERT, key, row);
    }

    public static Change delete(Map<String, Object> key) {
        return new Change(Kind.DELETE, key, null);
    }
}
