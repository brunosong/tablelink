package com.brunosong.tablelink.sync.domain;

// 동기화의 생애 (docs/domain/sync-model.md 3장)
// SNAPSHOTTING, FAILED 는 초기 복사 끝 알리기·커넥터 오류 감지를 만들 때 더한다
public enum SyncStatus {
    DRAFT,     // 만들었지만 시작 전
    RUNNING,   // 원본의 변경을 따라가는 중
    PAUSED     // 운영자가 멈춤. 변경은 원본 DB 슬롯에 쌓인다
}
