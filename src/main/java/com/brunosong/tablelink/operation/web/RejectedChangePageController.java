package com.brunosong.tablelink.operation.web;

import com.brunosong.tablelink.operation.application.port.in.FindRejectedChanges;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

// 거절된 변경 화면 (docs/ui/operation-screens.md). 들어오는 포트를 부르고 규칙은 갖지 않는다
@Controller
class RejectedChangePageController {

    private final FindRejectedChanges findRejectedChanges;

    RejectedChangePageController(FindRejectedChanges findRejectedChanges) {
        this.findRejectedChanges = findRejectedChanges;
    }

    // 거절된 변경 목록, 최근 것부터
    @GetMapping("/rejected-changes")
    String list(Model model) {
        model.addAttribute("rejected", findRejectedChanges.findAll());
        return "rejected-changes/list";
    }
}
