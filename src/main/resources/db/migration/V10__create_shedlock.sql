-- 스케줄러 잠금 (ShedLock). 앱이 여러 대여도 한 차례는 한 대만 돈다 (docs/system/capture-failure.md F-4c)
-- 모양은 ShedLock 이 정한 것이다. 한 줄이 잠금 하나다 (name = @SchedulerLock 의 name)
CREATE TABLE shedlock (
    name       VARCHAR(64)  NOT NULL PRIMARY KEY,
    lock_until TIMESTAMP    NOT NULL,   -- 이때까지 잠겨 있다. 지나면 누구든 잡을 수 있다
    locked_at  TIMESTAMP    NOT NULL,   -- 잡은 때
    locked_by  VARCHAR(255) NOT NULL    -- 잡은 앱
);