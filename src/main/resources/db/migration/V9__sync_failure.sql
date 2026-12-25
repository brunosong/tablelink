-- 동기화가 실패한 이유와 때 (docs/system/capture-failure.md F-3)
-- 실패했을 때만 채운다. 다른 상태면 셋 다 비어 있다
-- detail 은 Connect 가 준 trace 원문이라 길다 (스택 트레이스 몇 KB). 그래서 TEXT 로 둔다
ALTER TABLE sync ADD COLUMN failure_cause  VARCHAR(255);
ALTER TABLE sync ADD COLUMN failure_detail TEXT;
ALTER TABLE sync ADD COLUMN failed_at      TIMESTAMPTZ;