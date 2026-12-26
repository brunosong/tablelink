package com.brunosong.tablelink.operator.application.service;

import com.brunosong.tablelink.operator.application.port.in.FindOperators;
import com.brunosong.tablelink.operator.application.port.out.OperatorRepository;
import com.brunosong.tablelink.operator.domain.Operator;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
class FindOperatorsService implements FindOperators {

    private final OperatorRepository operatorRepository;

    FindOperatorsService(OperatorRepository operatorRepository) {
        this.operatorRepository = operatorRepository;
    }

    @Override
    public List<Operator> findAll() {
        return operatorRepository.findAll();
    }

    @Override
    public Optional<Operator> findByLoginId(String loginId) {
        return operatorRepository.findByLoginId(loginId);
    }

    @Override
    public boolean existsAny() {
        return operatorRepository.existsAny();
    }
}
