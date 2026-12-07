package com.brunosong.tablelink.sync.domain;

import com.brunosong.tablelink.sync.ColumnMapping;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SyncTest {

    // 확인하는 것: 칸 매핑이 대상 기본 키 칸을 채우지 않으면 동기화를 만들 수 없다 (불변식 2)
    @Test
    void 대상_기본_키를_채우지_않으면_만들_수_없다() {
        // 준비 : item_id(대상 기본 키)를 빼고 title, price_won 만 짝짓는다.
        List<ColumnMapping> withoutKey = List.of(
                new ColumnMapping("name", "title"),
                new ColumnMapping("price", "price_won")
        );

        // 실행과 확인 : 만들려고 하면 예외가 난다.
        assertThrows(IllegalArgumentException.class,
                () -> new Sync("public.product", "item", "item_id", withoutKey));
    }
}