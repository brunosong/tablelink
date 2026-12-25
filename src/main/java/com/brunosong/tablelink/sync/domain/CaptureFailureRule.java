package com.brunosong.tablelink.sync.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

// 커넥터 상태를 보고 동기화가 실패했나 정하는 규칙 (docs/system/capture-failure.md F-2)
// - FAILED 는 한 번 보면 바로 실패다. Connect 는 FAILED task 를 스스로 다시 시작하지 않는다
// - UNASSIGNED 는 처음 본 뒤 20초가 되면 실패다. 잠깐은 정상일 수 있다
// 처음 UNASSIGNED 를 본 때는 부르는 쪽(유스케이스)이 기억해 준다
public final class CaptureFailureRule {

    static final Duration UNASSIGNED_LIMIT = Duration.ofSeconds(20);

    private CaptureFailureRule() {
        // 상태가 없는 규칙이라 만들지 않는다
    }

    // unassignedSince : 처음 UNASSIGNED 를 본 때. UNASSIGNED 가 아니면 null 이어도 된다
    public static Optional<Failure> judge(ConnectorState state, Instant unassignedSince, Instant now) {
        if (isFailed(state)) {
            return Optional.of(new Failure(causeOf(state.trace()), state.trace(), now));
        }
        if (isUnassigned(state) && Duration.between(unassignedSince, now).compareTo(UNASSIGNED_LIMIT) >= 0) {
            // 언제부터는 처음 본 때다. 실패로 판 때가 아니다
            return Optional.of(new Failure("Kafka Connect 가 커넥터를 맡지 않았다",
                    "커넥터 " + state.connector() + " / task " + state.task(), unassignedSince));
        }
        return Optional.empty();
    }

    // 커넥터만 보면 놓친다. task 도 본다 (F-1 실험 ②: 커넥터 RUNNING, task FAILED)
    public static boolean isUnassigned(ConnectorState state) {
        return "UNASSIGNED".equals(state.connector()) || "UNASSIGNED".equals(state.task());
    }

    private static boolean isFailed(ConnectorState state) {
        return "FAILED".equals(state.connector()) || "FAILED".equals(state.task());
    }

    // 원문을 운영자의 말로 바꾼다. 아는 원문만 바꾸고, 모르면 넓게 말한다. 원문은 detail 에 그대로 남는다
    private static String causeOf(String trace) {
        if (trace != null && trace.contains("password authentication failed")) {
            return "원본 DB 비밀번호가 맞지 않는다";
        }
        return "변경 잡기가 오류로 멈췄다";
    }
}