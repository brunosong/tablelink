/**
 * 동기화 운영 (핵심). 거절된 변경을 남기고, 동기화마다 상태와 지연을 보여 준다.<p>부르는 것: sync, apply (다시 넣기). 듣는 이벤트: apply 의 ChangeRejected
 *
 * <p>모듈 지도: docs/system/module-map.md
 * 이 패키지 바로 아래 둔 타입만 다른 모듈이 쓸 수 있다. 하위 패키지는 모두 숨긴 것이다.
 * 업무 규칙은 하위 패키지 domain 에 스프링 없이 둔다.
 */
@ApplicationModule(displayName = "동기화 운영", allowedDependencies = { "sync", "apply" })
package com.brunosong.tablelink.operation;

import org.springframework.modulith.ApplicationModule;
