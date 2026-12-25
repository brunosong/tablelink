package com.brunosong.tablelink.sync.application.service;

import com.brunosong.tablelink.sync.application.port.in.CheckCaptures;
import com.brunosong.tablelink.sync.application.port.out.ChangeCapture;
import com.brunosong.tablelink.sync.application.port.out.SyncRepository;
import com.brunosong.tablelink.sync.domain.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@Slf4j
class CheckCapturesService implements CheckCaptures {

    private final SyncRepository syncRepository;
    private final ChangeCapture changeCapture;

    // 처음 UNASSIGNED 를 본 때 (동기화 id → 때). 메모리에만 둔다. 앱을 다시 켜면 처음부터 센다 (F-2)
    private final Map<Long, Instant> unassignedSince = new ConcurrentHashMap<>();

    CheckCapturesService(SyncRepository syncRepository, ChangeCapture changeCapture) {
        this.syncRepository = syncRepository;
        this.changeCapture = changeCapture;
    }

    // 트랜잭션을 걸지 않는다. Connect 에 묻는 동안 앱 DB 연결을 쥐고 있지 않게. 저장은 저장소가 하나씩 한다
    @Override
    public void checkAll() {
        Instant now = Instant.now();
        int asked = 0;
        for (Sync sync : syncRepository.findAll()) {
            if (sync.getStatus() != SyncStatus.RUNNING) {
                unassignedSince.remove(sync.getId());   // 멈춘 동기화는 셀 것이 없다
                continue;
            }
            asked++;
            changeCapture.connectorState(sync).ifPresent(state -> check(sync.getId(), state, now));
        }
        // 평소에는 안 보인다. 앱이 여러 대일 때 누가 돌았나 볼 때 켠다 (F-4c)
        log.debug("커넥터 {}개의 상태를 물었다", asked);
    }

    private void check(Long syncId, ConnectorState state, Instant now) {
        if (CaptureFailureRule.isUnassigned(state)) {
            unassignedSince.putIfAbsent(syncId, now);   // 처음 본 때만 적는다. 이미 있으면 그대로
        } else {
            unassignedSince.remove(syncId);             // 풀렸다. 다음에 다시 보면 처음부터 센다
        }
        CaptureFailureRule.judge(state, unassignedSince.get(syncId), now)
                .ifPresent(failure -> failIfStillRunning(syncId, failure));
    }

    // Connect 에 묻는 사이 운영자가 멈췄을 수 있다. 바꾸기 직전에 다시 읽어, 멈춤을 실패로 덮지 않는다
    private void failIfStillRunning(Long syncId, Failure failure) {
        syncRepository.findById(syncId)
                .filter(sync -> sync.getStatus() == SyncStatus.RUNNING)
                .ifPresent(sync -> {
                    sync.fail(failure);
                    syncRepository.save(sync);
                    unassignedSince.remove(syncId);
                    log.warn("동기화 {} 를 실패로 바꿨다: {}", syncId, failure.cause());
                });
    }
}