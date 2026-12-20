package com.brunosong.tablelink.database.application.port.out;

import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseFacts;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

// 나가는 포트: DB 에 붙어 시험에 필요한 사실을 읽는다. 판단은 하지 않는다
@SecondaryPort
public interface DatabaseProbe {

    DatabaseFacts read(Database database, String password);   // 붙지 못하면 CannotConnectException
}
