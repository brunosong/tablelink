-- 동기화가 고른 원본·대상 DB 와 원본 기본 키 칸 (docs/system/table-pick.md 12장)
-- 빈 값을 허락하지 않는다. 이미 있던 동기화 15 는 이 마이그레이션 전에 API 로 지웠다 (12장 ㄷ)
-- DB id 는 앱 DB 의 registered_database 를 가리키지만 외래 키는 두지 않는다. 표가 다른 모듈(database) 것이라서다
ALTER TABLE sync ADD COLUMN source_database_id BIGINT       NOT NULL;
ALTER TABLE sync ADD COLUMN source_key_column  VARCHAR(255) NOT NULL;
ALTER TABLE sync ADD COLUMN target_database_id BIGINT       NOT NULL;
