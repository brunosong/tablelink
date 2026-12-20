package com.brunosong.tablelink.database.application.service;

import com.brunosong.tablelink.database.application.port.in.ProbeDatabase;
import com.brunosong.tablelink.database.application.port.out.DatabaseProbe;
import com.brunosong.tablelink.database.domain.CannotConnectException;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.ProbeResult;
import org.springframework.stereotype.Service;

@Service
class ProbeDatabaseService implements ProbeDatabase {

    private final DatabaseProbe databaseProbe;

    ProbeDatabaseService(DatabaseProbe databaseProbe) {
        this.databaseProbe = databaseProbe;
    }

    @Override
    public ProbeResult probe(String name, DatabaseRole role, DatabaseKind kind,
                             String host, int port, String dbname, String username, String password) {
        Database database = new Database(name, role, kind, host, port, dbname, username);   // 원본 MySQL 이면 여기서 막힌다
        try {
            return database.judge(databaseProbe.read(database, password));
        } catch (CannotConnectException e) {
            // 붙지 못한 것도 시험 결과다. 예외로 내보내지 않고 접속 ✕ 한 줄로 돌려준다
            return ProbeResult.cannotConnect(e.getMessage());
        }
    }
}
