package com.brunosong.tablelink.sync.domain;

import com.brunosong.tablelink.sync.ColumnMapping;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class TableRulesTest {
    // 확인하는 것: 기본 키가 두 컬럼인 원본 테이블은 고를 수 없다 (T-2c 결정 2)
    // "기본 키가 있나" 만 보면 통과해 버려서 틀리기 쉽다
    @Test
    void 기본_키가_두_컬럼인_원본은_고를_수_없다() {
        // 준비: 주문 줄처럼 두 컬럼이 합쳐 한 행을 가리키는 테이블
        List<String> primaryKey = List.of("order_id", "line_no");

        // 실행
        Optional<String> reason = TableRules.whyNotSource(primaryKey);

        // 확인 : 이유가 나온다
        assertEquals(Optional.of("기본 키가 두 컬럼 이상인 테이블은 아직 동기화할 수 없다"), reason);
    }

    // 확인하는 것: 기본 키가 맞아도 기본 스키마가 아닌 대상 테이블은 고를 수 없다 (T-2b)
    // 이름만 저장해서, 골라도 apply 가 public.item 에 써 버린다
    @Test
    void 기본_스키마가_아닌_대상은_고를_수_없다() {
        // 실행: report.item, 기본 키 한 컬럼, 기본 스키마는 public
        Optional<String> reason = TableRules.whyNotTarget("report", "public", List.of("item_id"));

        // 확인: 기본 키가 아니라 스키마 때문이라고 나온다
        assertEquals(Optional.of("지금은 public 스키마의 테이블만 받는다"), reason);
    }

    // 확인하는 것: 원본에 없는 컬럼에서 보내는 매핑은 막는다 (T-4d-1 의 bdoy → content)
    // 막지 않으면 apply 가 조용히 건너뛰어 대상 content 가 늘 비어 있다. 오류가 나지 않아 아무도 모른다
    @Test
    void 원본에_없는_컬럼에서_보내는_매핑은_막는다() {
        // 준비: 원본 memo(id, body), 대상 memo_copy(memo_id, content). content 는 빈 값 허용이다
        List<ColumnMapping> typo = List.of(
                new ColumnMapping("id", "memo_id"),
                new ColumnMapping("bdoy", "content"));

        // 실행
        Optional<String> reason = TableRules.whyMappingsDoNotFit(
                List.of("id", "body"), List.of("memo_id", "content"), List.of("memo_id"), typo);

        // 확인: 원본 컬럼 이름을 짚는다
        assertEquals(Optional.of("원본 테이블에 없는 컬럼이다: bdoy"), reason);
    }
}
