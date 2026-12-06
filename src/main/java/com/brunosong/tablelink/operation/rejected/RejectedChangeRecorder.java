package com.brunosong.tablelink.operation.rejected;

import com.brunosong.tablelink.apply.ChangeRejected;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

// 반영이 거절한 변경을 받아 거절된 변경으로 남긴다
@Component
public class RejectedChangeRecorder {

    private final RejectedChangeRepository repository;

    RejectedChangeRecorder(RejectedChangeRepository repository) {
        this.repository = repository;
    }

    // 내보낸 쪽 트랜잭션이 커밋된 뒤에 불린다. 저장은 새 트랜잭션에서 한다.
    @ApplicationModuleListener
    void on(ChangeRejected event) {
        repository.save(new RejectedChange(event.topic(), event.partition(), event.offset(),
                event.key(), event.value(), event.reason(), event.rejectedAt()));
    }
}
