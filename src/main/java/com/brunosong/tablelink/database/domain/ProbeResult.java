package com.brunosong.tablelink.database.domain;

import java.util.List;

// 연결 시험 결과. 모두 통과해야 등록할 수 있다
public record ProbeResult(List<ProbeCheck> checks) {

    // 접속부터 안 되면 나머지는 시험하지 못한다. 접속 한 줄만 남긴다
    public static ProbeResult cannotConnect(String reason) {
        return new ProbeResult(List.of(ProbeCheck.fail(ProbeItem.CONNECT, reason)));
    }

    public boolean passed() {
        return checks.stream().allMatch(ProbeCheck::passed);
    }
}
