package com.brunosong.tablelink.operation.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RejectedChangeTest {

    // 확인하는 것: JSON 에서 읽은 작은 숫자 키(Integer)도 다시 넣을 키(Long)로 내준다
    // instanceof Long 만 보면 {"id":310} 같은 키를 모두 막는 실수를 잡는다
    @Test
    void Integer_로_읽힌_숫자_키도_내준다() {
        // 준비 : 저장소가 JSON {"id":310} 을 읽으면 값이 Integer 310 이 된다. 그 모양을 그대로 만든다
        RejectedChange rejected = rejectedWithKey(Map.of("id", 310));

        // 실행
        Map<String, Long> key = rejected.numericKey();

        // 확인 : Long 310 으로 바뀌어 나온다
        assertEquals(Map.of("id", 310L), key);
    }

    // 확인하는 것: 문자 키는 막는다. 신호의 filter 에 글자가 섞이는 것을 막는 마지막 문이다 (retry.md 7장)
    @Test
    void 문자_키는_다시_넣을_수_없다() {
        // 준비 : 문자 키에 OR 1=1 이 섞인 경우
        RejectedChange rejected = rejectedWithKey(Map.of("code", "a OR 1=1"));

        // 실행 + 확인 : 예외가 난다 (웹에서는 409)
        assertThrows(IllegalStateException.class, rejected::numericKey);
    }

    // 확인하는 것: 이미 다시 넣은 줄은 또 다시 넣을 수 없다. 줄 하나가 한 번의 처리 기록이다 (retry.md 6장)
    @Test
    void 다시_넣은_것은_또_다시_넣을_수_없다() {
        // 준비 : 한 번 다시 넣은 거절된 변경
        RejectedChange rejected = rejectedWithKey(Map.of("id", 310));
        rejected.markRetried(Instant.now());

        // 실행 + 확인 : 두 번째는 예외가 난다 (웹에서는 409, 화면에서는 빨간 줄)
        assertThrows(IllegalStateException.class, () -> rejected.markRetried(Instant.now()));
    }

    // 키만 다르고 나머지는 이 테스트와 상관없는 값
    private static RejectedChange rejectedWithKey(Map<String, Object> rowKey) {
        return new RejectedChange("tablelink.public.product", 0, 0L, "{}", "{}",
                "public.product", "u", rowKey, "제약 위반", Instant.now());
    }
}