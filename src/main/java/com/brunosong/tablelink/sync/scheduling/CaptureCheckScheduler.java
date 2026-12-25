package com.brunosong.tablelink.sync.scheduling;

import com.brunosong.tablelink.sync.application.port.in.CheckCaptures;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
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
    // 잠금: 앱이 여러 대면 잠금을 잡은 한 대만 돈다. 못 잡은 앱은 이번 차례를 건너뛴다
    //   lockAtMostFor  1분 : 잡은 앱이 죽어도 1분 뒤에는 풀린다. 한 차례가 이보다 오래 걸리면 안 된다
    //   lockAtLeastFor 5초 : 빨리 끝나도 5초는 쥐고 있는다. 바로 뒤에 다른 앱이 같은 차례를 또 돌지 않게
    @Scheduled(fixedDelay = 10, timeUnit = TimeUnit.SECONDS)
    @SchedulerLock(name = "checkCaptures", lockAtMostFor = "PT1M", lockAtLeastFor = "PT5S")
    void check() {
        checkCaptures.checkAll();
    }
}
