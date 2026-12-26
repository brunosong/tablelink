package com.brunosong.tablelink.operator.login;

import com.brunosong.tablelink.operator.application.port.in.FindOperators;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthenticatedAuthorizationManager;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManagers;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;

// 어느 주소를 로그인 없이 열지 정한다 (docs/ui/operator-screens.md U-3)
@Configuration
class LoginConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, FindOperators findOperators) throws Exception {
        // 기본은 폼을 그릴 때 토큰과 세션을 만든다. 화면 머리가 길어 그 전에 응답이 나가기 시작하면 세션을 못 만들어
        // 로그인 전 화면이 중간에 끊긴다. 이름을 null 로 두면 화면을 그리기 전에 만든다
        XorCsrfTokenRequestAttributeHandler tokenBeforeRendering = new XorCsrfTokenRequestAttributeHandler();
        tokenBeforeRendering.setCsrfRequestAttributeName(null);

        return http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/login").permitAll()
                        // 운영자가 0명이면 아무도 로그인할 수 없다. 그때만 등록 화면을 연다
                        .requestMatchers("/operators/new").access(AuthorizationManagers.anyOf(
                                AuthenticatedAuthorizationManager.authenticated(),
                                (authentication, context) -> new AuthorizationDecision(!findOperators.existsAny())))
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .usernameParameter("loginId")
                        .defaultSuccessUrl("/syncs"))
                // http/sync.http 처럼 화면 없이 API 를 부를 때
                .httpBasic(Customizer.withDefaults())
                // 화면(쿠키)은 위조 방지 토큰을 검사한다. Authorization 헤더는 다른 사이트의 폼이 붙일 수 없어 검사하지 않는다
                .csrf(csrf -> csrf
                        .csrfTokenRequestHandler(tokenBeforeRendering)
                        .ignoringRequestMatchers(request -> {
                            String header = request.getHeader("Authorization");
                            return header != null && header.startsWith("Basic ");
                        }))
                .build();
    }
}
