package com.brunosong.tablelink.sync.domain;

// 동기화의 생애 (docs/domain/sync-model.md 3장)
// SNAPSHOTTING 은 초기 복사 끝 알리기를 만들 때 더한다
public enum SyncStatus {
    DRAFT,     // 만들었지만 시작 전
    RUNNING,   // 원본의 변경을 따라가는 중
    PAUSED,    // 운영자가 멈춤. 변경은 원본 DB 슬롯에 쌓인다
    FAILED     // 커넥터가 멈춤. 운영자가 누르지 않았는데 변경이 안 흐른다. 변경은 슬롯에 쌓인다
}
