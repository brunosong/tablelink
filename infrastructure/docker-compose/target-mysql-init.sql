-- 원본 product 를 받을 대상 표. 칸 이름이 원본과 달라서 칸 매핑으로 짝지어야 한다
CREATE TABLE goods (
    goods_no   BIGINT PRIMARY KEY,
    goods_name VARCHAR(100) NOT NULL,
    unit_price INT NOT NULL
) DEFAULT CHARSET = utf8mb4;
