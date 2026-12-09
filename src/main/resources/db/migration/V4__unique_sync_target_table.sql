-- 대상 표 하나에는 동기화가 하나뿐이다 (불변식 3, docs/domain/sync-model.md)
-- 앱의 검사(CreateSyncService)는 동시에 온 요청 둘을 놓칠 수 있어 DB 가 마지막으로 막는다
ALTER TABLE sync ADD CONSTRAINT sync_target_table_unique UNIQUE (target_table);
