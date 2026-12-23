package com.brunosong.tablelink.sync.application.port.in;

import com.brunosong.tablelink.sync.domain.Sync;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;

// 유스케이스: 동기화 목록을 본다 (들어오는 포트)
@PrimaryPort
public interface FindSyncs {

    List<Sync> findAll();   // id 순

    SyncDetail find(Long syncId);   // 없으면 IllegalArgumentException

}
