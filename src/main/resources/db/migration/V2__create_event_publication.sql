CREATE TABLE event_publication (
    id                     UUID NOT NULL PRIMARY KEY,
    listener_id            TEXT NOT NULL,                -- 받을 리스너 (메서드 이름까지)
    event_type             TEXT NOT NULL,                -- 이벤트 클래스
    serialized_event       TEXT NOT NULL,                -- 이벤트 내용 (JSON)
    publication_date       TIMESTAMP WITH TIME ZONE NOT NULL,
    completion_date        TIMESTAMP WITH TIME ZONE,     -- 비어 있으면 아직 받는 쪽이 못 끝낸 것
    status                 TEXT,
    completion_attempts    INT,
    last_resubmission_date TIMESTAMP WITH TIME ZONE
);
CREATE INDEX event_publication_serialized_event_hash_idx ON event_publication USING hash (serialized_event);
CREATE INDEX event_publication_by_completion_date_idx ON event_publication (completion_date);