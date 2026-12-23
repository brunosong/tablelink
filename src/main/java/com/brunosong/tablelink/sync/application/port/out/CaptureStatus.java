package com.brunosong.tablelink.sync.application.port.out;

// 변경 잡기의 지금 상태. 커넥터는 Kafka Connect 가, 슬롯은 원본 DB 가 알려 준다
// 읽지 못하면 failure 에 이유가 있고 나머지는 비어 있다. 화면은 이 카드만 오류로 보인다
public record CaptureStatus(String connectorState, String taskState, boolean slotActive, String walHeld, String failure) {

    public CaptureStatus(String connectorState, String taskState, boolean slotActive, String walHeld) {
        this(connectorState, taskState, slotActive, walHeld, null);
    }

    public static CaptureStatus unreadable(String failure) {
        return new CaptureStatus(null, null, false, null, failure);
    }
}
