package com.brunosong.tablelink.sync.application.port.in;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.domain.Sync;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

// 유스케이스: 동기화 만들기 (들어오는 포트)
@PrimaryPort
public interface CreateSync {

    // 키 컬럼은 아직 요청에서 받는다. 다음 단계(T-4d)에서 고른 DB 의 테이블을 다시 읽어 정한다
    Sync create(Long sourceDatabaseId, String sourceTable, String sourceKeyColumn,
                Long targetDatabaseId, String targetTable, String targetKeyColumn,
                List<ColumnMapping> columnMappings);
}
