package com.brunosong.tablelink.operator.login;

import com.brunosong.tablelink.operator.application.port.in.FindOperators;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

// Spring Security 가 로그인할 때 부른다. 비밀번호가 맞는지는 Spring Security 가 해시로 견준다
@Service
class LoginOperatorService implements UserDetailsService {

    private final FindOperators findOperators;

    LoginOperatorService(FindOperators findOperators) {
        this.findOperators = findOperators;
    }

    @Override
    public UserDetails loadUserByUsername(String loginId) {
        return findOperators.findByLoginId(loginId)
                .map(LoginOperator::new)
                .orElseThrow(() -> new UsernameNotFoundException(loginId));
    }
}
