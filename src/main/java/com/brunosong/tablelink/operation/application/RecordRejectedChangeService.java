package com.brunosong.tablelink.operation.application;

import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class RecordRejectedChangeService implements RecordRejectedChange {

    private final RejectedChangeRepository rejectedChangeRepository;

    RecordRejectedChangeService(RejectedChangeRepository rejectedChangeRepository) {
        this.rejectedChangeRepository = rejectedChangeRepository;
    }

    @Override
    @Transactional
    public void record(RejectedChange rejectedChange) {
        rejectedChangeRepository.save(rejectedChange);
    }
}
