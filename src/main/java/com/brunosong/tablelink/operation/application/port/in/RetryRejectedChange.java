package com.brunosong.tablelink.operation.application.port.in;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

// 유스케이스: 거절된 변경 하나를 다시 넣는다 (들어오는 포트, retry.md 6장)
@PrimaryPort
public interface RetryRejectedChange {

    Result retry(Long id);

    // 무엇을 했나. 다시 읽기는 Kafka 를 돈 조금 뒤에 반영되고, 지우기는 그 자리에서 끝난다
    enum Result {
        REREAD_REQUESTED,      // 원본에 있어서 다시 읽게 했다
        DELETED_FROM_TARGET    // 원본에 없어서 대상에서 지웠다
    }
}
