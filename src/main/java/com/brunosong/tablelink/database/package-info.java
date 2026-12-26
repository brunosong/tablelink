/**
 * DB 등록 (지원). 원본·대상 DB 접속 정보를 저장하고, 테이블과 컬럼 목록을 읽어 준다.<p>등록한 사람의 이름을 보이려고 operator 만 부른다.
 *
 * <p>모듈 지도: docs/system/module-map.md
 * 이 패키지 바로 아래 둔 타입만 다른 모듈이 쓸 수 있다. 하위 패키지는 모두 숨긴 것이다.
 * 업무 규칙은 하위 패키지 domain 에 스프링 없이 둔다.
 */
@ApplicationModule(displayName = "DB 등록", allowedDependencies = "operator")
package com.brunosong.tablelink.database;

import org.springframework.modulith.ApplicationModule;
