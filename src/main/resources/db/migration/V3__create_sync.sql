-- 동기화: 원본 표 하나를 칸 매핑대로 대상 표 하나에 따라가게 하는 것 (docs/domain/sync-model.md)
CREATE TABLE sync (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_table      VARCHAR(255) NOT NULL,   -- 예: public.product
    target_table      VARCHAR(255) NOT NULL,   -- 예: item
    target_key_column VARCHAR(255) NOT NULL,   -- 대상 기본 키 칸
    status            VARCHAR(20)  NOT NULL    -- DRAFT, ... (SyncStatus 이름 그대로)
);

-- 칸 매핑: 동기화 하나에 여러 줄
CREATE TABLE sync_column_mapping (
    sync_id       BIGINT       NOT NULL REFERENCES sync (id),
    source_column VARCHAR(255) NOT NULL,
    target_column VARCHAR(255) NOT NULL
);