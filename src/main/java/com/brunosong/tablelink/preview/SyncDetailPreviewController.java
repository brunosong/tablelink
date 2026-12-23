package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

import static com.brunosong.tablelink.preview.Samples.row;

// 동기화 하나 화면 미리 보기 (docs/ui/operation-screens.md). 운영(지연, 거절)을 만들면 진짜로 바꾼다
@Controller
class SyncDetailPreviewController {

    @GetMapping("/preview/syncs/{id}")
    String detail(@PathVariable Long id, Model model) {
        model.addAttribute("sync", row("id", id, "status", "RUNNING",
                "sourceDb", "운영 원본", "sourceTable", "public.product",
                "targetDb", "분석 대상", "targetTable", "item", "targetKeyColumn", "item_id"));
        model.addAttribute("stats", row("lag", "1.2초", "backlog", "0", "applied", "1,284", "rejected", "2"));
        model.addAttribute("mappings", List.of(
                row("source", "id", "target", "item_id"),
                row("source", "name", "target", "title"),
                row("source", "price", "target", "price_won")));
        model.addAttribute("capture", row("connector", "tablelink_sync_" + id, "connectorState", "RUNNING",
                "taskState", "RUNNING", "slot", "tablelink_sync_" + id, "slotActive", true,
                "walHeld", "5.4 kB", "topic", "tablelink.public.product"));
        // 이 동기화의 것 중 아직 남은 것만
        model.addAttribute("rejected", RejectedPreviewController.samples().stream()
                .filter(r -> r.get("syncId") instanceof Number syncId && syncId.longValue() == id && "LEFT".equals(r.get("status")))
                .toList());
        model.addAttribute("history", List.of(
                row("at", "12-11 21:30", "what", "시작했다", "detail", "초기 복사 7행"),
                row("at", "12-11 21:29", "what", "만들었다", "detail", "컬럼 매핑 3개")));
        return "syncs/detail-sample";
    }
}
