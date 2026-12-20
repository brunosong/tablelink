package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.domain.CannotConnectException;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.ProbeItem;
import com.brunosong.tablelink.database.domain.ProbeResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProbeDatabaseServiceTest {

    // 확인하는 것: 붙지 못하면 예외 대신 "접속 ✕" 한 줄짜리 결과를 돌려준다. 나머지는 시험하지 않는다
    @Test
    void 붙지_못하면_접속_한_줄만_실패로_돌려준다() {
        // 준비 : 늘 접속에 실패하는 가짜 포트. 포트 메서드가 하나라 람다로 만든다
        ProbeDatabaseService service = new ProbeDatabaseService((database, password) -> {
            throw new CannotConnectException("password authentication failed", null);
        });

        // 실행
        ProbeResult result = service.probe("운영 원본", DatabaseRole.SOURCE, DatabaseKind.POSTGRESQL,
                "host.docker.internal", 15432, "source", "tablelink", "틀린 비밀번호");

        // 확인 : 결과는 접속 한 줄뿐이고, 실패다
        assertEquals(List.of(ProbeItem.CONNECT), result.checks().stream().map(check -> check.item()).toList());
        assertFalse(result.passed());
    }
}
