package com.brunosong.tablelink.operator.application.service;

import com.brunosong.tablelink.operator.OperatorNames;
import com.brunosong.tablelink.operator.application.port.out.OperatorRepository;
import com.brunosong.tablelink.operator.domain.Operator;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.stream.Collectors;

@Service
class OperatorNamesService implements OperatorNames {

    private final OperatorRepository operatorRepository;

    OperatorNamesService(OperatorRepository operatorRepository) {
        this.operatorRepository = operatorRepository;
    }

    @Override
    public Map<Long, String> findAll() {
        return operatorRepository.findAll().stream()
                .collect(Collectors.toMap(Operator::getId, Operator::getName));
    }
}
