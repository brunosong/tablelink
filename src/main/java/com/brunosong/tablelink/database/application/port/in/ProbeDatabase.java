package com.brunosong.tablelink.database.application.port.in;

import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.ProbeResult;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 등록하기 전에 DB 에 붙어 보고 동기화에 쓸 수 있는지 본다 (들어오는 포트)
@PrimaryPort
public interface ProbeDatabase {

    // 비밀번호는 시험에만 쓰고 남기지 않는다 (D-3 에서 둘 곳을 정한다)
    ProbeResult probe(String name, DatabaseRole role, DatabaseKind kind,
                      String host, int port, String dbname, String username, String password);
}
