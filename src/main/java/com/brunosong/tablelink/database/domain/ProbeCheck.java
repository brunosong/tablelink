package com.brunosong.tablelink.database.domain;

// 시험 하나의 결과. 실패면 이유와 고치는 법을 reason 에 적는다
public record ProbeCheck(ProbeItem item, boolean passed, String reason) {

    static ProbeCheck pass(ProbeItem item) {
        return new ProbeCheck(item, true, null);
    }

    static ProbeCheck fail(ProbeItem item, String reason) {
        return new ProbeCheck(item, false, reason);
    }
}
