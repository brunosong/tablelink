package com.brunosong.tablelink.database.application.port.out;

import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.database.domain.Database;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.List;

// 나가는 포트: DB 에 붙어 테이블, 컬럼, 기본 키를 읽는다
@SecondaryPort
public interface CatalogReader {

    List<TableInfo> read(Database database, String password);   // 붙지 못하면 CannotConnectException
}