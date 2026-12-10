package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.port.in.ControlSync;
import com.brunosong.tablelink.sync.application.port.in.CreateSync;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
class SyncController {

    private final CreateSync createSync;
    private final ControlSync controlSync;

    SyncController(CreateSync createSync, ControlSync controlSync) {
        this.createSync = createSync;
        this.controlSync = controlSync;
    }

    @PostMapping("/syncs")
    @ResponseStatus(HttpStatus.CREATED)
    Long create(@RequestBody CreateSyncRequest request) {
        return createSync.create(request.sourceTable(), request.targetTable(),
                request.targetKeyColumn(), request.columnMappings()).getId();
    }

    @PostMapping("/syncs/{id}/start")
    void start(@PathVariable Long id) {
        controlSync.start(id);
    }

    @PostMapping("/syncs/{id}/pause")
    void pause(@PathVariable Long id) {
        controlSync.pause(id);
    }

    @PostMapping("/syncs/{id}/resume")
    void resume(@PathVariable Long id) {
        controlSync.resume(id);
    }

    @DeleteMapping("/syncs/{id}")
    void delete(@PathVariable Long id) {
        controlSync.delete(id);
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
