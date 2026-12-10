package com.brunosong.tablelink.sync.application.port.in;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.domain.Sync;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

// 유스케이스: 동기화 만들기 (들어오는 포트)
@PrimaryPort
public interface CreateSync {

    Sync create(String sourceTable, String targetTable, String targetKeyColumn,
                List<ColumnMapping> columnMappings);
}
