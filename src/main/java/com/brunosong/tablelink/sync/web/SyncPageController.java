package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.sync.application.port.in.FindSyncs;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

// 화면 (docs/ui/sync-screens.md). REST 컨트롤러와 같은 포트를 부르고 규칙은 갖지 않는다
@Controller
class SyncPageController {

    private final FindSyncs findSyncs;

    SyncPageController(FindSyncs findSyncs) {
        this.findSyncs = findSyncs;
    }

    // 동기화 목록
    @GetMapping("/syncs")
    String list(Model model) {
        model.addAttribute("syncs", findSyncs.findAll());
        return "syncs/list";
    }
}
