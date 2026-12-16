package com.brunosong.tablelink.operation.application.service;

import com.brunosong.tablelink.apply.DeleteFromTarget;
import com.brunosong.tablelink.operation.application.port.in.RetryRejectedChange;
import com.brunosong.tablelink.operation.application.port.out.RejectedChangeRepository;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import com.brunosong.tablelink.sync.RereadSource;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
class RetryRejectedChangeService implements RetryRejectedChange {

    private final RejectedChangeRepository rejectedChangeRepository;
    private final RereadSource rereadSource;
    private final DeleteFromTarget deleteFromTarget;

    RetryRejectedChangeService(RejectedChangeRepository rejectedChangeRepository,
                               RereadSource rereadSource, DeleteFromTarget deleteFromTarget) {
        this.rejectedChangeRepository = rejectedChangeRepository;
        this.rereadSource = rereadSource;
        this.deleteFromTarget = deleteFromTarget;
    }

    // 원본의 지금 값으로 맞춘다. 원본에 있으면 다시 읽게 하고, 없으면 대상에서도 지운다 (retry.md 4장 ㄱ)
    @Override
    public Result retry(Long id) {
        RejectedChange rejectedChange = rejectedChangeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("없는 거절된 변경이다: " + id));
        Map<String, Long> key = rejectedChange.numericKey();

        if (rereadSource.reread(rejectedChange.getSourceTable(), key)) {
            return Result.REREAD_REQUESTED;
        }
        deleteFromTarget.delete(rejectedChange.getSourceTable(), key);
        return Result.DELETED_FROM_TARGET;
    }
}
