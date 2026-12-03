/**
 * 동기화 정의 (핵심). 동기화와 칸 매핑을 만들고 검사한다. 시작·멈춤·지우기를 하고 Debezium 커넥터를 다룬다.<p>부르는 것: database
 *
 * <p>모듈 지도: docs/system/module-map.md
 * 이 패키지 바로 아래 둔 타입만 다른 모듈이 쓸 수 있다. 하위 패키지는 모두 숨긴 것이다.
 * 업무 규칙은 하위 패키지 domain 에 스프링 없이 둔다.
 */
@ApplicationModule(displayName = "동기화 정의", allowedDependencies = "database")
package com.brunosong.tablelink.sync;

import org.springframework.modulith.ApplicationModule;
