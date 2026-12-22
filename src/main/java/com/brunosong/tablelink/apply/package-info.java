/**
 * 반영 (지원). Kafka 에서 변경을 읽어 컬럼 매핑대로 대상 테이블에 넣고, 고치고, 지운다.<p>부르는 것: sync, database. 내보내는 이벤트: ChangeRejected
 *
 * <p>모듈 지도: docs/system/module-map.md
 * 이 패키지 바로 아래 둔 타입만 다른 모듈이 쓸 수 있다. 하위 패키지는 모두 숨긴 것이다.
 * 업무 규칙은 하위 패키지 domain 에 스프링 없이 둔다.
 */
@ApplicationModule(displayName = "반영", allowedDependencies = { "sync", "database" })
package com.brunosong.tablelink.apply;

import org.springframework.modulith.ApplicationModule;
