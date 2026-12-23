package com.brunosong.tablelink.operation.application.port.in;

import com.brunosong.tablelink.apply.Backlog;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import com.brunosong.tablelink.sync.SyncDetail;

import java.util.List;

// 동기화 하나 화면에 보일 것: sync 가 아는 것 + apply 가 아는 밀린 변경 수 + operation 이 남긴 거절된 변경
public record SyncOverview(SyncDetail sync, Backlog backlog, List<RejectedChange> rejectedChanges) {
}
