-- 처음 흐름에서 따라갈 원본 표 하나. 기본 키가 있어야 한다(동기화 불변식 1)
CREATE TABLE product (
    id    BIGINT PRIMARY KEY,
    name  VARCHAR(100) NOT NULL,
    price INTEGER NOT NULL
);

INSERT INTO product (id, name, price) VALUES
    (1, '연필', 500),
    (2, '공책', 1500);
