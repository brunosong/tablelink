package com.brunosong.tablelink.operation.application.port.in;

import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 거절된 변경 하나를 남긴다 (들어오는 포트)
@PrimaryPort
public interface RecordRejectedChange {

    void record(RejectedChange rejectedChange);
}
