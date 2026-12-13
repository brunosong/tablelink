package com.brunosong.tablelink.operation.application.service;

import com.brunosong.tablelink.operation.application.port.in.FindRejectedChanges;
import com.brunosong.tablelink.operation.application.port.out.RejectedChangeRepository;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
class FindRejectedChangesService implements FindRejectedChanges {

    private final RejectedChangeRepository rejectedChangeRepository;

    FindRejectedChangesService(RejectedChangeRepository rejectedChangeRepository) {
        this.rejectedChangeRepository = rejectedChangeRepository;
    }

    @Override
    public List<RejectedChange> findAll() {
        return rejectedChangeRepository.findAll();
    }
}
