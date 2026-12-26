-- 운영자: tablelink 를 쓰는 사람 (docs/ui/operator-screens.md)
CREATE TABLE operator (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name          VARCHAR(50)  NOT NULL,   -- 화면에 "등록한 사람"으로 보일 이름
    login_id      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(255) NOT NULL,   -- 예: {bcrypt}$2a$10$... 원문은 어디에도 두지 않는다
    registered_at TIMESTAMPTZ  NOT NULL,
    CONSTRAINT operator_login_id_unique UNIQUE (login_id)
);
