package com.brunosong.tablelink.database.application.port.out;

import com.brunosong.tablelink.database.domain.Database;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import javax.sql.DataSource;

// 등록된 DB 의 주소와 비밀번호로 연결 풀을 만든다
@SecondaryPort
public interface ConnectionFactory {

    DataSource create(Database database, String password);
}
