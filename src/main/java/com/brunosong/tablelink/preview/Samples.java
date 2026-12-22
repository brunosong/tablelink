package com.brunosong.tablelink.preview;

import java.util.LinkedHashMap;
import java.util.Map;

// 미리 보기용 샘플 데이터. 로컬 docker compose 의 DB 와 테이블 이름을 따라 만들었다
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
}
