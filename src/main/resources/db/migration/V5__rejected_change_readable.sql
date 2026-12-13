-- 거절된 변경을 사람이 읽을 수 있게 (O-1). 반영이 메시지를 풀어 둔 것을 함께 남긴다
-- V5 전에 남은 줄은 비어 있다. 받은 메시지(message_key, message_value)는 그대로 있다
ALTER TABLE rejected_change
    ADD COLUMN source_table VARCHAR(255),   -- 원본 표: public.product
    ADD COLUMN op           VARCHAR(1),     -- Debezium 종류: c 넣기, u 고치기, d 지우기, r 처음 읽기
    ADD COLUMN row_key      TEXT;           -- 원본 키: {id=306}