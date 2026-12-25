package com.brunosong.tablelink.operation.web;

import com.brunosong.tablelink.operation.application.port.in.FindSyncOverview;
import com.brunosong.tablelink.operation.application.port.in.SyncOverview;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.time.Instant;

// 동기화 하나 화면 (docs/ui/operation-screens.md 1장). 여러 모듈의 것을 모아 보여서 operation 에 둔다
@Controller
@RequiredArgsConstructor
class SyncOverviewPageController {

    private final FindSyncOverview findSyncOverview;

    @GetMapping("/syncs/{id}")
    String detail(@PathVariable Long id, Model model) {
        SyncOverview overview = findSyncOverview.find(id);
        model.addAttribute("detail", overview.sync());
        model.addAttribute("backlog", overview.backlog());
        model.addAttribute("leftRejectedCount", overview.leftRejectedCount());
        model.addAttribute("recentRejected", overview.recentRejected());
        model.addAttribute("now", Instant.now());   // 실패 상자의 "N분째"
        return "syncs/detail";
    }
}
