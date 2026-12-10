package com.brunosong.tablelink.sync.application;

import com.brunosong.tablelink.sync.domain.Sync;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

// 나가는 포트: 원본 표의 변경 잡기(CDC). 유스케이스는 Debezium 도 Kafka Connect 도 모른다
@SecondaryPort
public interface ChangeCapture {

    void start(Sync sync);   // 이 동기화의 원본 표 변경을 잡기 시작한다
}
