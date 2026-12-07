package com.brunosong.tablelink.sync;

import com.brunosong.tablelink.sync.persistence.SyncRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

// sync 가 다른 모듈에 공개하는 것: 원본 표의 칸 매핑을 알려 준다
@Service
public class SyncMappings {

    private final SyncRepository syncRepository;

    SyncMappings(SyncRepository syncRepository) {
        this.syncRepository = syncRepository;
    }

    // 칸 매핑 목록은 처음에 읽지 않고 쓸 때 읽는다(lazy). 그래서 트랜잭션 안에서 꺼내 담아야 한다
    @Transactional(readOnly = true)
    public Optional<SyncMapping> findBySourceTable(String sourceTable) {
        return syncRepository.findBySourceTable(sourceTable)
                .map(sync -> new SyncMapping(sync.getTargetTable(), sync.getTargetKeyColumn(),
                        List.copyOf(sync.getColumnMappings())));
    }
}
