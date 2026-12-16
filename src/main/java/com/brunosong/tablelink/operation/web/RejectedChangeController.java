package com.brunosong.tablelink.operation.web;

import com.brunosong.tablelink.operation.application.port.in.RetryRejectedChange;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.*;

// 화면용 API. 화면(RejectedChangePageController)이 /rejected-changes 를 쓰므로 API 는 /api 아래에 둔다
@RestController
@RequestMapping("/api/rejected-changes")
class RejectedChangeController {

    private final RetryRejectedChange retryRejectedChange;

    RejectedChangeController(RetryRejectedChange retryRejectedChange) {
        this.retryRejectedChange = retryRejectedChange;
    }

    @PostMapping("/{id}/retry")
    RetryRejectedChange.Result retry(@PathVariable Long id) {
        return retryRejectedChange.retry(id);
    }

    // 없는 번호면 400 과 이유
    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail rejected(IllegalArgumentException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    // 숫자 키가 아니거나 동기화가 없으면 409
    @ExceptionHandler(IllegalStateException.class)
    ProblemDetail conflict(IllegalStateException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }
}
