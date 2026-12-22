package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;
import java.util.Map;

import static com.brunosong.tablelink.preview.Samples.row;

// 거절된 변경 화면 미리 보기 (docs/ui/operation-screens.md). 이유는 지금까지 실제로 남은 거절을 따라 썼다
@Controller
class RejectedPreviewController {

    static List<Map<String, Object>> samples() {
        return List.of(
                row("id", 14, "at", "12-11 17:11", "syncId", 12, "flow", "public.product → item",
                        "op", "u", "key", "id = 306", "status", "LEFT", "offset", 102,
                        "reason", "new row for relation \"item\" violates check constraint \"item_price_won_check\"",
                        "value", "{ \"id\": 306, \"name\": \"자\", \"price\": -1 }"),
                row("id", 13, "at", "12-11 16:52", "syncId", 12, "flow", "public.product → item",
                        "op", "c", "key", "id = 311", "status", "LEFT", "offset", 92,
                        "reason", "value too long for type character varying(50)",
                        "value", "{ \"id\": 311, \"name\": \"아주 긴 이름 …\", \"price\": 500 }"),
                row("id", 12, "at", "12-10 22:40", "syncId", null, "flow", "public.product",
                        "op", "u", "key", "id = 10", "status", "RETRIED", "offset", 85,
                        "reason", "원본 테이블 public.product 에 동기화가 없다",
                        "value", "{ \"id\": 10, \"name\": \"연필\", \"price\": 990 }"),
                row("id", 11, "at", "12-09 14:03", "syncId", 8, "flow", "public.product → item",
                        "op", "c", "key", "id = 306", "status", "DISCARDED", "offset", 61,
                        "reason", "new row for relation \"item\" violates check constraint \"item_price_won_check\"",
                        "value", "{ \"id\": 306, \"name\": \"자\", \"price\": -1 }"));
    }

    @GetMapping("/preview/rejected-changes")
    String list(Model model) {
        model.addAttribute("rejected", samples());
        return "rejected/list";
    }

    @GetMapping("/preview/rejected-changes/{id}")
    String detail(@PathVariable int id, Model model) {
        model.addAttribute("r", samples().stream().filter(r -> r.get("id").equals(id)).findFirst().orElseThrow());
        return "rejected/detail";
    }
}
