package com.brunosong.tablelink.database.web;

import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;

// DB 등록 화면의 입력. 비밀번호는 다시 그릴 때 화면에 넣지 않는다
record DatabaseForm(String name, DatabaseRole role, DatabaseKind kind,
                    String host, Integer port, String dbname, String username, String password) {

    // 처음 열 때 로컬 원본 값을 채워 둔다. 앱과 Connect 가 함께 쓰는 주소다 (database.md 1장)
    static DatabaseForm empty() {
        return new DatabaseForm("운영 원본", DatabaseRole.SOURCE, DatabaseKind.POSTGRESQL,
                "source-postgres", 15432, "source", "tablelink", null);
    }
}
