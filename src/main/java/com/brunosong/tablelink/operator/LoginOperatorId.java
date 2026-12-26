package com.brunosong.tablelink.operator;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.lang.annotation.*;

// 컨트롤러 인자에 붙이면 로그인한 운영자의 번호가 들어온다. 다른 모듈은 Spring Security 를 몰라도 된다
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@AuthenticationPrincipal(expression = "id")
public @interface LoginOperatorId {
}
