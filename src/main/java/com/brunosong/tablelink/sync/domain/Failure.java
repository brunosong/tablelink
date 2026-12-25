package com.brunosong.tablelink.sync.domain;

import java.time.Instant;

// 동기화가 왜, 언제부터 실패했나 (값 객체). 화면의 실패 상자가 이 셋을 보인다
// cause  : 운영자의 말. 예: 원본 DB 비밀번호가 맞지 않는다
// detail : Connect 가 준 원문. 예: FATAL: password authentication failed ...
// since  : 처음 실패로 본 때. "N분째" 를 여기서 센다
public record Failure(String cause, String detail, Instant since) {
}
