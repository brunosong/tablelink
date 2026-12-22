package com.brunosong.tablelink.apply.domain;

import com.brunosong.tablelink.sync.ColumnMapping;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 원본 테이블 행 하나의 변경. 대상에 "있게 하거나(UPSERT)" "없게 하거나(DELETE)" 둘 중 하나다
// key, row 는 컬럼 이름 → 값. DELETE 에는 row 가 없다
public record Change(Kind kind, Map<String, Object> key, Map<String, Object> row) {

    public enum Kind { UPSERT, DELETE }

    public static Change upsert(Map<String, Object> key, Map<String, Object> row) {
        return new Change(Kind.UPSERT, key, row);
    }

    public static Change delete(Map<String, Object> key) {
        return new Change(Kind.DELETE, key, null);
    }

    // 컬럼 매핑대로 원본 컬럼 이름을 대상 컬럼 이름으로 바꾼 변경을 만든다. 매핑에 없는 원본 컬럼은 버린다
    // 키도 바꾼다: 원본 키 {"id": 5} → 대상 키 {"item_id": 5}. 대상에서는 대상 컬럼 이름으로 찾아 지운다
    public Change mappedBy(List<ColumnMapping> columnMappings) {
        return new Change(kind, rename(key, columnMappings), row == null ? null : rename(row, columnMappings));
    }

    private static Map<String, Object> rename(Map<String, Object> columns, List<ColumnMapping> columnMappings) {
        Map<String, Object> renamed = new LinkedHashMap<>();   // 매핑 순서를 지킨다. SQL 컬럼 순서가 늘 같다
        for (ColumnMapping m : columnMappings) {
            if (columns.containsKey(m.sourceColumn())) {
                renamed.put(m.targetColumn(), columns.get(m.sourceColumn()));   // 값이 null 이어도 옮긴다
            }
        }
        return renamed;
    }
}
