-- 거절된 변경의 처리 상태 (다시 넣기 R-3e). 다시 넣어도 줄은 지우지 않고 상태만 바꾼다. 무엇을 다시 넣었는지가 기록이다
-- 이미 남은 줄은 모두 "남음"이다
ALTER TABLE rejected_change
    ADD COLUMN status     VARCHAR(16) NOT NULL DEFAULT 'LEFT',   -- LEFT 남음, RETRIED 다시 넣음
    ADD COLUMN retried_at TIMESTAMP WITH TIME ZONE;               -- 다시 넣은 때. 남음이면 비어 있다
