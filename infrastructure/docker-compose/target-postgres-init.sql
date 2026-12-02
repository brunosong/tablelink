-- 원본 product 를 받을 대상 표. 칸 이름이 원본과 달라서 칸 매핑으로 짝지어야 한다
CREATE TABLE item (
    item_id   BIGINT PRIMARY KEY,
    title     VARCHAR(100) NOT NULL,
    price_won INTEGER NOT NULL
);
