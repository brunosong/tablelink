package com.brunosong.tablelink.apply.domain;

import com.brunosong.tablelink.sync.ColumnMapping;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ChangeTest {

    // 확인하는 것: 지우기는 키도 대상 컬럼 이름으로 바뀐다. 원본 이름(id)으로 남으면 대상에서 행을 못 찾는다
    @Test
    void 지우기는_키를_대상_컬럼_이름으로_바꾼다() {
        // 준비 : 원본 product 의 id=5 를 지운 변경, 컬럼 매핑은 id → item_id
        Change delete = Change.delete(Map.of("id", 5));
        List<ColumnMapping> columnMappings = List.of(
                new ColumnMapping("id", "item_id"),
                new ColumnMapping("name", "title")
        );

        // 실행 : 컬럼 매핑대로 바꾼다.
        Change mapped = delete.mappedBy(columnMappings);

        // 확인 : 키는 대상 컬럼 이름(item_id)이고 값은 그대로다
        assertEquals(Map.of("item_id", 5), mapped.key());
    }
}
