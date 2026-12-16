package com.brunosong.tablelink.operation.application.service;

import com.brunosong.tablelink.apply.DeleteFromTarget;
import com.brunosong.tablelink.operation.application.port.in.RetryRejectedChange;
import com.brunosong.tablelink.operation.application.port.out.RejectedChangeRepository;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import com.brunosong.tablelink.sync.RereadSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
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
    // 줄은 지우지 않고 "다시 넣음"으로 바꿔 남긴다 (R-3e)
    @Override
    @Transactional
    public Result retry(Long id) {
        RejectedChange rejectedChange = rejectedChangeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("없는 거절된 변경이다: " + id));
        // 규칙부터 본다. 이미 다시 넣은 줄이나 문자 키면 원본에 신호를 넣기 전에 막힌다
        rejectedChange.markRetried(Instant.now());
        Map<String, Long> key = rejectedChange.numericKey();

        Result result;
        if (rereadSource.reread(rejectedChange.getSourceTable(), key)) {
            result = Result.REREAD_REQUESTED;
        } else {
            deleteFromTarget.delete(rejectedChange.getSourceTable(), key);
            result = Result.DELETED_FROM_TARGET;
        }
        rejectedChangeRepository.save(rejectedChange);
        return result;
    }
}
