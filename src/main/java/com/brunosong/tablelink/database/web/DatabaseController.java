package com.brunosong.tablelink.database.web;

import com.brunosong.tablelink.database.CatalogUnavailableException;
import com.brunosong.tablelink.database.DatabaseCatalog;
import com.brunosong.tablelink.database.TableInfo;
import com.brunosong.tablelink.database.application.port.in.ProbeDatabase;
import com.brunosong.tablelink.database.application.port.in.RegisterDatabase;
import com.brunosong.tablelink.database.domain.DatabaseKind;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.ProbeCheck;
import com.brunosong.tablelink.database.domain.ProbeResult;
import com.brunosong.tablelink.operator.LoginOperatorId;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

import java.util.List;

// 화면용 API. 등록된 DB 화면이 /databases 를 쓰므로 API 는 /api 아래에 둔다
@RestController
@RequestMapping("/api/databases")
class DatabaseController {

    private final ProbeDatabase probeDatabase;
    private final RegisterDatabase registerDatabase;
    private final DatabaseCatalog databaseCatalog;

    DatabaseController(ProbeDatabase probeDatabase, RegisterDatabase registerDatabase,
                       DatabaseCatalog databaseCatalog) {
        this.probeDatabase = probeDatabase;
        this.registerDatabase = registerDatabase;
        this.databaseCatalog = databaseCatalog;
    }

    // 연결 시험. 실패해도 200 이다. 시험은 끝났고, 결과가 실패일 뿐이다
    @PostMapping("/test")
    ProbeResponse test(@RequestBody ProbeRequest request) {
        ProbeResult result = probeDatabase.probe(request.name(), request.role(), request.kind(),
                request.host(), request.port(), request.dbname(), request.username(), request.password());
        return new ProbeResponse(result.passed(), result.checks());
    }

    // 등록. 연결 시험에 실패하면 400 (rejected 핸들러가 이유를 돌려준다)
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Long register(@RequestBody ProbeRequest request, @LoginOperatorId Long operatorId) {
        return registerDatabase.register(request.name(), request.role(), request.kind(),
                request.host(), request.port(), request.dbname(), request.username(), request.password(), operatorId).getId();
    }

    // 등록된 DB 의 테이블, 컬럼, 기본 키. tablelink 가 만든 신호 테이블도 그대로 보인다 (database.md 11장)
    @GetMapping("/{id}/tables")
    List<TableInfo> tables(@PathVariable Long id) {
        return databaseCatalog.tables(id);
    }

    // 규칙을 어기면 400 과 이유를 돌려준다 (예: 원본 MySQL)
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejected(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    // 지금 테이블을 읽을 수 없으면(붙지 못함, 비밀번호 없음) 409 와 이유. 운영자가 DB 를 켜거나 다시 등록해서 고친다
    // 붙은 뒤 질의가 깨지는 고장(IllegalStateException)은 잡지 않아 500 그대로다
    @ExceptionHandler(CatalogUnavailableException.class)
    ProblemDetail catalogUnavailable(CatalogUnavailableException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    record ProbeRequest(String name, DatabaseRole role, DatabaseKind kind,
                        String host, int port, String dbname, String username, String password) {
    }

    // ProbeResult.passed() 는 record 컬럼이 아니라 JSON 에 안 나온다. 화면이 바로 쓰게 함께 싣는다
    record ProbeResponse(boolean passed, List<ProbeCheck> checks) {
    }
}
