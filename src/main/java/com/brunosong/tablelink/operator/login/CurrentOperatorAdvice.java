package com.brunosong.tablelink.operator.login;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

// 모든 화면에 로그인한 운영자의 이름을 넘긴다. 왼쪽 메뉴 아래에 보인다. 로그인하지 않았으면 null
@ControllerAdvice
class CurrentOperatorAdvice {

    @ModelAttribute("currentOperator")
    String currentOperator(@AuthenticationPrincipal LoginOperator operator) {
        return operator == null ? null : operator.getName();
    }
}
