package com.brunosong.tablelink.operator.login;

import com.brunosong.tablelink.operator.domain.Operator;
import org.springframework.security.core.userdetails.User;

import java.util.List;

// 로그인한 운영자. Spring Security 가 아는 모양(User)에 화면에 보일 이름을 더한다. 권한은 나누지 않아 비어 있다
class LoginOperator extends User {

    private final String name;

    LoginOperator(Operator operator) {
        super(operator.getLoginId(), operator.getPasswordHash(), List.of());
        this.name = operator.getName();
    }

    String getName() {
        return name;
    }
}
