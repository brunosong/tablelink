package com.brunosong.tablelink.operator.application.service;

import com.brunosong.tablelink.operator.application.port.in.RegisterOperator;
import com.brunosong.tablelink.operator.application.port.out.OperatorRepository;
import com.brunosong.tablelink.operator.application.port.out.PasswordHasher;
import com.brunosong.tablelink.operator.domain.Operator;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
class RegisterOperatorService implements RegisterOperator {

    private final OperatorRepository operatorRepository;
    private final PasswordHasher passwordHasher;

    RegisterOperatorService(OperatorRepository operatorRepository, PasswordHasher passwordHasher) {
        this.operatorRepository = operatorRepository;
        this.passwordHasher = passwordHasher;
    }

    @Override
    public Operator register(String name, String loginId, String password) {
        Operator.checkPassword(password);
        Operator operator = new Operator(name, loginId, passwordHasher.hash(password), Instant.now());

        // 동시에 둘이 들어오면 여기를 함께 지난다. 그때는 DB 유일 제약(V11)이 막는다
        if (operatorRepository.existsByLoginId(loginId)) {
            throw new IllegalArgumentException("이미 있는 로그인 아이디다: " + loginId);
        }
        return operatorRepository.save(operator);
    }
}
