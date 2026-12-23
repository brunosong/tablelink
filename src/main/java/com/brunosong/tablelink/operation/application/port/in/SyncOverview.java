package com.brunosong.tablelink.operation.application.port.in;

import com.brunosong.tablelink.apply.Backlog;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import com.brunosong.tablelink.sync.SyncDetail;

import java.util.List;

// 동기화 하나 화면에 보일 것: sync 가 아는 것 + apply 가 아는 밀린 변경 수 + operation 이 남긴 거절된 변경
public record SyncOverview(SyncDetail sync, Backlog backlog, List<RejectedChange> rejectedChanges) {

    // 운영자가 아직 처리하지 않은 거절 수. 다시 넣은 것은 이미 처리해서 세지 않는다
    public long leftRejectedCount() {
        return rejectedChanges.stream()
                .filter(r -> r.getStatus() == RejectedChange.Status.LEFT)
                .count();
    }

    // 최근 거절 5줄. 상태와 상관없이 최근 것부터 (저장소가 최근 것부터 준다)
    public List<RejectedChange> recentRejected() {
        return rejectedChanges.stream().limit(5).toList();
    }
}
