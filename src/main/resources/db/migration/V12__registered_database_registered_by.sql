-- 등록한 운영자와 때 (docs/ui/operator-screens.md U-4)
-- 로그인이 생기기 전에 등록한 DB 는 누가 했는지 알 수 없어 빈 값을 허락한다. 새로 등록할 때는 도메인이 빠지지 않게 막는다
-- registered_by 는 operator 를 가리키지만 외래 키는 두지 않는다. 테이블이 다른 모듈(operator) 것이라서다
ALTER TABLE registered_database ADD COLUMN registered_by BIGINT;
ALTER TABLE registered_database ADD COLUMN registered_at TIMESTAMPTZ;
