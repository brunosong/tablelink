package com.brunosong.tablelink.database.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseTest {

    // 확인하는 것: 원본은 PostgreSQL 만 받는다. MySQL 원본은 커넥터를 만들 수 없다
    @Test
    void 원본은_MYSQL_로_등록할_수_없다() {
        // 실행 + 확인 : 원본 + MYSQL로 만들면 예외가 난다 (웹에서는 400)
        assertThrows(IllegalArgumentException.class, () ->
                new Database("운영 원본", DatabaseRole.SOURCE, DatabaseKind.MYSQL,
                        "host.docker.internal",23306, "source", "tablelink"));
    }

    // 확인하는 것: D-2a 의 reader(복제 권한 없음, 테이블 0개)는 두 줄이 실패하고, 결과도 실패다
    @Test
    void 복제_권한과_테이블이_없는_원본은_시험에_실패한다() {
        // 준비 : 원본 DB 와, reader 로 읽은 것과 같은 사실
        Database source = new Database("운영 원본", DatabaseRole.SOURCE, DatabaseKind.POSTGRESQL,
                "host.docker.internal", 15432, "source", "reader");
        DatabaseFacts facts = new DatabaseFacts("logical", false, 0);

        // 실행
        ProbeResult result = source.judge(facts);

        // 확인 : 실패한 것은 복제 권한과 테이블 둘이다. 접속과 wal_level 은 통과한다
        assertEquals(List.of(ProbeItem.REPLICATION, ProbeItem.TABLES), failedItems(result));
        assertFalse(result.passed());
    }

    // 확인하는 것: 대상은 wal_level 과 복제 권한을 보지 않는다. 대상 MySQL 은 그 값이 아예 없다
    @Test
    void 대상은_wal_level_을_보지_않는다() {
        // 준비 : 대상 MySQL 과, wal_level 이 없는(null) 사실
        Database target = new Database("운영 대상", DatabaseRole.TARGET, DatabaseKind.MYSQL,
                "host.docker.internal", 23306, "target", "tablelink");
        DatabaseFacts facts = new DatabaseFacts(null, false, 1);

        // 실행
        ProbeResult result = target.judge(facts);

        // 확인 : 시험은 접속과 테이블 둘뿐이고, 모두 통과한다
        assertEquals(List.of(ProbeItem.CONNECT, ProbeItem.TABLES),
                result.checks().stream().map(ProbeCheck::item).toList());
        assertTrue(result.passed());
    }

    // 실패한 시험만 골라 낸다
    private static List<ProbeItem> failedItems(ProbeResult result) {
        return result.checks().stream().filter(check -> !check.passed()).map(ProbeCheck::item).toList();
    }
}