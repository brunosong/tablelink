package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

import static com.brunosong.tablelink.preview.Samples.row;

// 커넥터가 멈춘 동기화 화면 미리 보기 (docs/system/capture-failure.md). 실패 감지(F-2~F-5)를 만들면 진짜 목록·상세로 옮긴다
// 샘플은 F-1 실험 그대로다: 24 는 비밀번호가 틀려 task FAILED, 20 은 Kafka 를 끄고 켠 뒤 UNASSIGNED
@Controller
class CaptureFailurePreviewController {

    private static final Map<Long, Map<String, Object>> FAILURES = Map.of(
            24L, row("kind", "TASK_FAILED", "since", "12-24 21:42", "for", "3분째",
                    "summary", "원본 DB 비밀번호가 맞지 않는다",
                    "connectorState", "RUNNING", "taskState", "FAILED",
                    "trace", "FATAL: password authentication failed for user \"tablelink\"",
                    "todo", "원본 DB 비밀번호(비밀 저장소 db-3)를 고친 뒤 다시 시작한다"),
            20L, row("kind", "UNASSIGNED", "since", "12-24 21:37", "for", "2분째",
                    "summary", "Kafka Connect 가 커넥터를 맡지 않았다",
                    "connectorState", "UNASSIGNED", "taskState", "RUNNING",
                    "trace", "Offset reader closed while attempting to read offsets",
                    "todo", "다시 시작한다. 그래도 안 풀리면 Kafka Connect 를 다시 켠다"));

    @GetMapping("/preview/syncs-failed")
    String list(Model model) {
        model.addAttribute("syncs", List.of(
                row("id", 20, "status", "FAILED", "sourceTable", "public.product", "targetTable", "item", "mappings", 3,
                        "failure", FAILURES.get(20L)),
                row("id", 21, "status", "RUNNING", "sourceTable", "public.memo", "targetTable", "memo_copy", "mappings", 2,
                        "failure", null),
                row("id", 24, "status", "FAILED", "sourceTable", "public.memo", "targetTable", "memo_report", "mappings", 2,
                        "failure", FAILURES.get(24L))));
        return "syncs/list-failed-sample";
    }

    @GetMapping("/preview/syncs-failed/{id}")
    String detail(@PathVariable Long id, Model model) {
        boolean product = id == 20;
        model.addAttribute("sync", row("id", id, "status", "FAILED",
                "sourceDb", "운영 원본", "sourceTable", product ? "public.product" : "public.memo",
                "targetDb", product ? "분석 대상" : "리포트 대상", "targetTable", product ? "item" : "memo_report"));
        model.addAttribute("failure", FAILURES.getOrDefault(id, FAILURES.get(24L)));
        model.addAttribute("capture", row("slotActive", false, "walHeld", "76 kB"));
        model.addAttribute("mappings", product
                ? List.of(row("source", "id", "target", "item_id"), row("source", "name", "target", "title"),
                        row("source", "price", "target", "price_won"))
                : List.of(row("source", "id", "target", "memo_id"), row("source", "body", "target", "content")));
        return "syncs/detail-failed-sample";
    }
}
