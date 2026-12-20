package com.brunosong.tablelink.database.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseTest {

    // 확인하는 것: 원본은 PostgreSQL 만 받는다. MySQL 원본은 커넥터를 만들 수 없다
    @Test
    void 원본은_MYSQL_로_등록할_수_없다() {
        // 실행 + 확인 : 원본 + MYSQL로 만들면 예외가 난다 (웹에서는 400)
        assertThrows(IllegalArgumentException.class, () ->
                new Database("운영 원본", DatabaseRole.SOURCE, DatabaseKind.MYSQL,
                        "host.docker.internal",23306, "source", "tablelink"));
    }
}