package com.brunosong.tablelink.operator.login;

import com.brunosong.tablelink.operator.application.port.in.FindOperators;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

// 로그인 화면. 아이디와 비밀번호를 받는 POST /login 은 Spring Security 가 처리한다
@Controller
class LoginPageController {

    private final FindOperators findOperators;

    LoginPageController(FindOperators findOperators) {
        this.findOperators = findOperators;
    }

    // 운영자가 0명이면 로그인할 사람이 없다. 첫 운영자 등록으로 보낸다
    @GetMapping("/login")
    String login() {
        return findOperators.existsAny() ? "operators/login" : "redirect:/operators/new";
    }
}
