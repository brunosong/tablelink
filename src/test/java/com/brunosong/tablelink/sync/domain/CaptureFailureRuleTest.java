package com.brunosong.tablelink.sync.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class CaptureFailureRuleTest {

    private static final Instant SEEN = Instant.parse("2026-12-25T10:00:00Z");

    // 확인하는 것: 커넥터가 RUNNING 이어도 task 가 FAILED 면 바로 실패다 (F-1 실험 ②). 커넥터만 보면 놓친다
    @Test
    void task_만_FAILED_여도_바로_실패다() {
        // 준비 : 비밀번호가 틀렸을 때 Connect 가 준 모양 그대로
        ConnectorState state = new ConnectorState("RUNNING", "FAILED",
                "org.postgresql.util.PSQLException: FATAL: password authentication failed for user \"tablelink\"");

        // 실행 : UNASSIGNED 가 아니니 처음 본 때는 없다
        Optional<Failure> failure = CaptureFailureRule.judge(state, null, SEEN);

        // 확인 : 실패이고, 원인은 운영자의 말로 바뀌고, 원문은 그대로 남는다
        assertTrue(failure.isPresent());
        assertEquals("원본 DB 비밀번호가 맞지 않는다", failure.get().cause());
        assertEquals(state.trace(), failure.get().detail());
    }

    // 확인하는 것: UNASSIGNED 는 20초가 안 되면 실패가 아니고, 20초가 되면 실패다. 언제부터는 처음 본 때다
    @Test
    void UNASSIGNED_는_20초가_되어야_실패다() {
        // 준비 : Kafka 를 껐다 켠 뒤 Connect 가 준 모양 그대로 (F-1 실험 ①-b)
        ConnectorState state = new ConnectorState("UNASSIGNED", "RUNNING", null);

        // 실행과 확인 : 처음 본 뒤 19초째는 아직 실패가 아니다
        assertTrue(CaptureFailureRule.judge(state, SEEN, SEEN.plusSeconds(19)).isEmpty());

        // 실행과 확인 : 20초째는 실패이고, 언제부터는 처음 본 때다
        Optional<Failure> failure = CaptureFailureRule.judge(state, SEEN, SEEN.plusSeconds(20));
        assertTrue(failure.isPresent());
        assertEquals(SEEN, failure.get().since());
    }
}