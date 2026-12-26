package com.brunosong.tablelink.operator.web;

// 운영자 등록 화면의 입력. 비밀번호는 다시 그릴 때 화면에 넣지 않는다
record OperatorForm(String name, String loginId, String password) {
}
