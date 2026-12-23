package com.brunosong.tablelink.sync.application.port.in;

import com.brunosong.tablelink.sync.application.port.out.CaptureStatus;
import com.brunosong.tablelink.sync.domain.Sync;

// 동기화 하나 화면에 보일 것: 동기화와, 고른 원본·대상 DB 의 이름
public record SyncDetail(Sync sync, String sourceDatabaseName, String targetDatabaseName, CaptureStatus captureStatus) {
}
