package com.brunosong.tablelink.operation.application.port.in;

import com.brunosong.tablelink.sync.SyncDetail;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 동기화 하나가 잘 따라가고 있는지 본다 (들어오는 포트, docs/ui/operation-screens.md 1장)
@PrimaryPort
public interface FindSyncOverview {

    SyncDetail find(Long syncId);   // 없으면 IllegalArgumentException
}
