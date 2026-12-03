package com.brunosong.tablelink;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

/**
 * 확인하는 것: 모듈 지도(docs/system/module-map.md)의 규칙을 코드가 지키는가.
 * - 모듈끼리 고리가 없다
 * - 다른 모듈의 숨긴 것(하위 패키지)을 쓰지 않는다
 * 앱을 띄우지 않고 클래스만 읽어서 검사한다. DB 나 Kafka 가 없어도 돈다.
 */
class ModularityTests {

    ApplicationModules modules = ApplicationModules.of(TablelinkApplication.class);

    @Test
    void 모듈_경계를_지킨다() {
        modules.forEach(System.out::println);   // 찾은 모듈 목록을 찍어 본다
        modules.verify();
    }
}
