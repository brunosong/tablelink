package com.brunosong.tablelink.operation.application.service;

import com.brunosong.tablelink.operation.application.port.in.FindRejectedChanges;
import com.brunosong.tablelink.operation.application.port.out.RejectedChangeRepository;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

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

    @Override
    public Optional<RejectedChange> findById(Long id) {
        return rejectedChangeRepository.findById(id);
    }
}
