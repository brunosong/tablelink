package com.brunosong.tablelink.database.application.port.in;

import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: DB 를 등록한다. 연결 시험을 통과해야 저장한다 (들어오는 포트)
@PrimaryPort
public interface RegisterDatabase {

    Database register(String name, DatabaseRole role, DatabaseKind kind,
                      String host, int port, String dbname, String username, String password,
                      Long operatorId);
}
