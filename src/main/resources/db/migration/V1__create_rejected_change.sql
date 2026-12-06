-- 거절된 변경: 행의 값 때문에 대상이 받지 않은 변경 하나 (docs/system/apply.md 거절 기준 ①)
CREATE TABLE rejected_change (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    topic           VARCHAR(255) NOT NULL,   -- 어느 동기화의 변경인가. 동기화 정의를 만들면 동기화 id 로 바꾼다
    kafka_partition INTEGER      NOT NULL,   -- 토픽 안 어디에 있던 메시지인가
    kafka_offset    BIGINT       NOT NULL,
    message_key     TEXT         NOT NULL,   -- 받은 메시지 그대로. 나중에 다시 넣을 때 쓴다
    message_value   TEXT         NOT NULL,
    reason          TEXT         NOT NULL,   -- 대상 DB가 준 에러 메시지
    rejected_at     TIMESTAMPTZ  NOT NULL
);