package com.brunosong.tablelink.operation.event;

import com.brunosong.tablelink.apply.ChangeRejected;
import com.brunosong.tablelink.operation.application.port.in.RecordRejectedChange;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

// 반영(apply)이 내보낸 ChangeRejected 를 받아 거절된 변경으로 남긴다. apply 의 이벤트 모양은 여기서 끝난다
@Component
class ChangeRejectedListener {

    private final RecordRejectedChange recordRejectedChange;

    ChangeRejectedListener(RecordRejectedChange recordRejectedChange) {
        this.recordRejectedChange = recordRejectedChange;
    }

    // 내보낸 쪽 트랜잭션이 커밋된 뒤에 불린다. 저장은 새 트랜잭션에서 한다.
    @ApplicationModuleListener
    void on(ChangeRejected event) {
        recordRejectedChange.record(new RejectedChange(event.topic(), event.partition(), event.offset(),
                event.key(), event.value(),
                event.sourceTable(), event.op(), event.rowKey(),
                event.reason(), event.rejectedAt()));
    }
}
