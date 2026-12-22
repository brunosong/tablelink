package com.brunosong.tablelink.sync.application.port.in;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.domain.Sync;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

// 유스케이스: 동기화 만들기 (들어오는 포트)
@PrimaryPort
public interface CreateSync {

    // 고른 DB 의 테이블을 다시 읽어 검사한다. 키 컬럼은 DB 가 준 값을 쓴다
    // 테이블은 "스키마.이름" 이다 (고르기 화면과 같다). 읽지 못하면 CatalogUnavailableException
    Sync create(Long sourceDatabaseId, String sourceTable, Long targetDatabaseId, String targetTable,
                List<ColumnMapping> columnMappings);
}
