package com.brunosong.tablelink.operation.application.service;

import com.brunosong.tablelink.apply.ChangeBacklog;
import com.brunosong.tablelink.operation.application.port.in.FindSyncOverview;
import com.brunosong.tablelink.operation.application.port.in.SyncOverview;
import com.brunosong.tablelink.operation.application.port.out.RejectedChangeRepository;
import com.brunosong.tablelink.sync.SyncDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// sync 가 아는 것(원본·대상, 매핑, 변경 잡기), apply 가 아는 것(밀린 변경), operation 이 남긴 거절된 변경을 모은다
@Service
@RequiredArgsConstructor
class FindSyncOverviewService implements FindSyncOverview {

    private final SyncDetails syncDetails;
    private final ChangeBacklog changeBacklog;
    private final RejectedChangeRepository rejectedChangeRepository;

    @Override
    public SyncOverview find(Long syncId) {
        return new SyncOverview(syncDetails.find(syncId),
                changeBacklog.count(syncId),
                rejectedChangeRepository.findBySync(syncId));
    }
}
