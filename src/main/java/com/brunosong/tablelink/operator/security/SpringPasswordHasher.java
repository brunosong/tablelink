package com.brunosong.tablelink.operator.security;

import com.brunosong.tablelink.operator.application.port.out.PasswordHasher;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

// 해시 앞에 방식 이름({bcrypt})을 붙여 둔다. 나중에 방식을 바꿔도 옛 해시로 로그인할 수 있다
@Component
class SpringPasswordHasher implements PasswordHasher {

    private final PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Override
    public String hash(String password) {
        // bcrypt 는 72바이트까지만 받는다 (영어 72자, 한글 24자)
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("비밀번호가 너무 길다. 영어로 72자, 한글로 24자까지 넣는다");
        }
        return encoder.encode(password);
    }
}
