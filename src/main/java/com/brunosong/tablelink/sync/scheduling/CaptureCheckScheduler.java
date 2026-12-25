package com.brunosong.tablelink.sync.scheduling;

import com.brunosong.tablelink.sync.application.port.in.CheckCaptures;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

// 10초마다 커넥터가 멈췄나 본다. 규칙은 유스케이스와 도메인에 있다. 여기는 부르기만 한다
@Component
class CaptureCheckScheduler {

    private final CheckCaptures checkCaptures;

    CaptureCheckScheduler(CheckCaptures checkCaptures) {
        this.checkCaptures = checkCaptures;
    }

    // fixedDelay: 앞 차례가 끝난 뒤부터 10초를 센다. Connect 가 느려도 차례끼리 겹치지 않는다
    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    void check() {
        checkCaptures.checkAll();
    }
}
