package com.brunosong.tablelink.operator.login;

import com.brunosong.tablelink.operator.domain.Operator;
import org.springframework.security.core.userdetails.User;

import java.util.List;

// 로그인한 운영자. Spring Security 가 아는 모양(User)에 화면에 보일 이름과 번호를 더한다. 권한은 나누지 않아 비어 있다
class LoginOperator extends User {

    private final Long id;
    private final String name;

    LoginOperator(Operator operator) {
        super(operator.getLoginId(), operator.getPasswordHash(), List.of());
        this.id = operator.getId();
        this.name = operator.getName();
    }

    // @LoginOperatorId 가 읽는다
    public Long getId() {
        return id;
    }

    String getName() {
        return name;
    }
}
