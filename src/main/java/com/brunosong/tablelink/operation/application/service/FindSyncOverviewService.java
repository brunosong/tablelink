package com.brunosong.tablelink.operation.application.service;

import com.brunosong.tablelink.operation.application.port.in.FindSyncOverview;
import com.brunosong.tablelink.sync.SyncDetail;
import com.brunosong.tablelink.sync.SyncDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// 지금은 sync 가 아는 것만 넘긴다. 밀린 변경(apply), 거절된 변경(operation)은 다음 단계에서 여기서 더한다
@Service
@RequiredArgsConstructor
class FindSyncOverviewService implements FindSyncOverview {

    private final SyncDetails syncDetails;

    @Override
    public SyncDetail find(Long syncId) {
        return syncDetails.find(syncId);
    }
}
