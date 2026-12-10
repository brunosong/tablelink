package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.CreateSync;
import com.brunosong.tablelink.sync.application.StartSync;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
class SyncController {

    private final CreateSync createSync;
    private final StartSync startSync;

    SyncController(CreateSync createSync, StartSync startSync) {
        this.createSync = createSync;
        this.startSync = startSync;
    }

    @PostMapping("/syncs")
    @ResponseStatus(HttpStatus.CREATED)
    Long create(@RequestBody CreateSyncRequest request) {
        return createSync.create(request.sourceTable(), request.targetTable(),
                request.targetKeyColumn(), request.columnMappings()).getId();
    }

    @PostMapping("/syncs/{id}/start")
    void start(@PathVariable Long id) {
        startSync.start(id);
    }

    // 규칙을 어기면 400 과 이유를 돌려준다
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejected(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    // 지금 상태에서 할 수 없는 일이면 409 (예: 이미 시작한 것을 또 시작)
    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail conflict(IllegalStateException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    record CreateSyncRequest(String sourceTable, String targetTable,
                             String targetKeyColumn, List<ColumnMapping> columnMappings) {
    }
}
