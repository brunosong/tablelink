package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.database.CatalogUnavailableException;
import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.port.in.ControlSync;
import com.brunosong.tablelink.sync.application.port.in.CreateSync;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 화면용 API. 화면(SyncPageController)이 /syncs 를 쓰므로 API 는 /api 아래에 둔다
@RestController
@RequestMapping("/api/syncs")
class SyncController {

    private final CreateSync createSync;
    private final ControlSync controlSync;

    SyncController(CreateSync createSync, ControlSync controlSync) {
        this.createSync = createSync;
        this.controlSync = controlSync;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Long create(@RequestBody CreateSyncRequest request) {
        return createSync.create(request.sourceDatabaseId(), request.sourceTable(),
                request.targetDatabaseId(), request.targetTable(), request.columnMappings()).getId();
    }

    @PostMapping("/{id}/start")
    void start(@PathVariable Long id) {
        controlSync.start(id);
    }

    @PostMapping("/{id}/pause")
    void pause(@PathVariable Long id) {
        controlSync.pause(id);
    }

    @PostMapping("/{id}/resume")
    void resume(@PathVariable Long id) {
        controlSync.resume(id);
    }

    @DeleteMapping("/{id}")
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

    // 고른 DB 의 테이블을 지금 읽을 수 없으면 409 와 이유 (DB 가 꺼짐, 비밀번호 없음)
    @ExceptionHandler(CatalogUnavailableException.class)
    ProblemDetail catalogUnavailable(CatalogUnavailableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    record CreateSyncRequest(Long sourceDatabaseId, String sourceTable, Long targetDatabaseId, String targetTable,
                             List<ColumnMapping> columnMappings) {
    }
}
