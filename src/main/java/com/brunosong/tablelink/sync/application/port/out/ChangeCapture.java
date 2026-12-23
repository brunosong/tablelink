package com.brunosong.tablelink.sync.application.port.out;

import com.brunosong.tablelink.database.DatabaseAddress;
import com.brunosong.tablelink.sync.CaptureStatus;
import com.brunosong.tablelink.sync.domain.Sync;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import javax.sql.DataSource;
import java.util.Map;

// 나가는 포트: 원본 테이블의 변경 잡기(CDC). 유스케이스는 Debezium 도 Kafka Connect 도 모른다
// 원본 DB 에 직접 붙는 일(신호 테이블, 슬롯 지우기, 다시 읽기)은 유스케이스가 빌려 준 연결(source)로 한다
@SecondaryPort
public interface ChangeCapture {

    void start(Sync sync, DataSource source, DatabaseAddress address);   // 이 동기화의 원본 테이블 변경을 잡기 시작한다

    void pause(Sync sync);    // 변경 잡기를 멈춘다. 그동안의 변경은 원본 DB 슬롯에 쌓인다

    void resume(Sync sync);   // 멈춘 자리부터 다시 잡는다

    void remove(Sync sync, DataSource source);   // 변경 잡기를 정리한다 (커넥터, 슬롯, publication, 신호 테이블). 다시 이어 읽을 수 없다

    boolean reread(Sync sync, DataSource source, Map<String, Long> key);   // 원본에 그 행이 있으면 다시 읽어 보내고 true, 없으면 false

    CaptureStatus status(Sync sync, DataSource source);   // 시작한 동기화만. 커넥터와 원본 슬롯의 지금 상태
}
