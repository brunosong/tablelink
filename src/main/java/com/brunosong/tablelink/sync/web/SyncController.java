package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.CreateSync;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
class SyncController {

    private final CreateSync createSync;

    SyncController(CreateSync createSync) {
        this.createSync = createSync;
    }

    @PostMapping("/syncs")
    @ResponseStatus(HttpStatus.CREATED)
    Long create(@RequestBody CreateSyncRequest request) {
        return createSync.create(request.sourceTable(), request.targetTable(),
                request.targetKeyColumn(), request.columnMappings()).getId();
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
