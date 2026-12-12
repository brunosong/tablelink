package com.brunosong.tablelink.preview;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// 미리 보기용 샘플 데이터. 로컬 docker compose 의 DB 와 표 이름을 따라 만들었다
final class Samples {

    private Samples() {
    }

    // 키, 값, 키, 값 … 순서로 한 줄을 만든다. 화면은 row.name 처럼 읽는다
    static Map<String, Object> row(Object... keyValues) {
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            row.put((String) keyValues[i], keyValues[i + 1]);
        }
        return row;
    }

    static List<Map<String, Object>> databases() {
        return List.of(
                row("id", 1, "name", "운영 원본", "role", "SOURCE", "kind", "PostgreSQL 16",
                        "address", "source-postgres:5432/source", "username", "tablelink",
                        "status", "OK", "checkedAt", "1분 전", "syncs", 1),
                row("id", 2, "name", "분석 대상", "role", "TARGET", "kind", "PostgreSQL 16",
                        "address", "target-postgres:5432/target", "username", "tablelink",
                        "status", "OK", "checkedAt", "1분 전", "syncs", 1),
                row("id", 3, "name", "리포트 대상", "role", "TARGET", "kind", "MySQL 8.4",
                        "address", "target-mysql:3306/target", "username", "report",
                        "status", "FAILED", "checkedAt", "3시간 전", "syncs", 0,
                        "error", "Access denied for user 'report'"));
    }
}
