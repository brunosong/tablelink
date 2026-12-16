package com.brunosong.tablelink.operation.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 거절된 변경 하나를 다시 넣는다 (들어오는 포트, retry.md 6장)
@PrimaryPort
public interface RetryRejectedChange {

    void retry(Long id);
}
