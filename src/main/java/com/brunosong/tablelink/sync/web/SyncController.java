package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.sync.domain.ColumnMapping;
import com.brunosong.tablelink.sync.domain.Sync;
import com.brunosong.tablelink.sync.persistence.SyncRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
class SyncController {

    private final SyncRepository syncRepository;

    SyncController(SyncRepository syncRepository) {
        this.syncRepository = syncRepository;
    }

    // 동기화 만들기. 규칙(불변식 2)은 Sync 생성자가 검사한다
    @PostMapping("/syncs")
    @ResponseStatus(HttpStatus.CREATED)
    Long create(@RequestBody CreateSyncRequest request) {
        Sync sync = new Sync(request.sourceTable(), request.targetTable(),
                request.targetKeyColumn(), request.columnMappings());
        return syncRepository.save(sync).getId();
    }

    // 규칙을 어기면 400 과 이유를 돌려준다
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejected(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    record CreateSyncRequest(String sourceTable, String targetTable,
                             String targetKeyColumn, List<ColumnMapping> columnMappings) {
    }
}
