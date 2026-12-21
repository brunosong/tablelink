-- 등록된 DB: 운영자가 접속 정보를 넣어 둔 원본 또는 대상 DB (docs/system/database.md)
-- 비밀번호는 여기 두지 않는다. 비밀 저장소에 db-{id} 로 둔다 (7장)
CREATE TABLE registered_database (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name     VARCHAR(255) NOT NULL,   -- 운영자가 붙인 이름
    role     VARCHAR(20)  NOT NULL,   -- SOURCE, TARGET (DatabaseRole 이름 그대로)
    kind     VARCHAR(20)  NOT NULL,   -- POSTGRESQL, MYSQL (DatabaseKind 이름 그대로)
    host     VARCHAR(255) NOT NULL,
    port     INT          NOT NULL,
    dbname   VARCHAR(255) NOT NULL,
    username VARCHAR(255) NOT NULL
);
