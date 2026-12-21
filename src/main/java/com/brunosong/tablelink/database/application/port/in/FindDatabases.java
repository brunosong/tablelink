package com.brunosong.tablelink.database.application.port.in;

import com.brunosong.tablelink.database.domain.Database;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

// 유스케이스: 등록된 DB 목록을 본다 (들어오는 포트)
@PrimaryPort
public interface FindDatabases {

    List<Database> findAll();   // id 순
}
