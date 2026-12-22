package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

import static com.brunosong.tablelink.preview.Samples.row;

// 동기화 만들기에서 테이블 고르기 미리 보기 (docs/ui/sync-screens.md 4장). DB 등록이 생기면 지금 만들기 화면을 이것으로 바꾼다
@Controller
class SyncPickPreviewController {

    @GetMapping("/preview/syncs/new")
    String newForm(Model model) {
        model.addAttribute("sources", List.of(row("id", 1, "name", "운영 원본", "ok", true)));
        model.addAttribute("targets", List.of(
                row("id", 2, "name", "분석 대상", "ok", true),
                row("id", 3, "name", "리포트 대상", "ok", false)));
        model.addAttribute("sourceTables", List.of("public.product", "public.orders", "public.customer"));
        model.addAttribute("targetTables", List.of("item", "order_line", "member"));

        // 원본 컬럼마다 한 줄. 대상 컬럼을 고르거나 받지 않는다
        model.addAttribute("targetColumns", List.of(
                row("name", "item_id", "type", "integer", "key", true),
                row("name", "title", "type", "varchar(50)", "key", false),
                row("name", "price_won", "type", "integer", "key", false),
                row("name", "memo", "type", "text", "key", false)));
        model.addAttribute("rows", List.of(
                row("source", "id", "type", "integer", "sourceKey", true, "target", "item_id", "check", "OK", "note", ""),
                row("source", "name", "type", "varchar(100)", "sourceKey", false, "target", "title", "check", "WARN",
                        "note", "대상이 더 짧다. 50자를 넘는 행은 거절된 변경이 된다"),
                row("source", "price", "type", "integer", "sourceKey", false, "target", "price_won", "check", "OK", "note", ""),
                row("source", "updated_at", "type", "timestamptz", "sourceKey", false, "target", "", "check", "SKIP", "note", "받지 않는다")));
        return "syncs/pick-sample";
    }
}
