package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

import static com.brunosong.tablelink.preview.Samples.row;

// 누가, 언제 등록했는지 미리 보기 (docs/ui/operator-screens.md U-4). by 가 null 이면 로그인이 생기기 전에 만든 것이다
@Controller
class RegisteredPreviewController {

    @GetMapping("/preview/registered")
    String registered(Model model) {
        model.addAttribute("syncs", List.of(
                row("id", 20, "source", "public.product", "target", "item", "mappings", 3, "status", "RUNNING", "by", null, "at", null),
                row("id", 21, "source", "public.memo", "target", "memo_copy", "mappings", 2, "status", "RUNNING", "by", null, "at", null),
                row("id", 25, "source", "public.orders", "target", "order_stat", "mappings", 4, "status", "DRAFT", "by", "김운영", "at", "2026-12-27 10:12")));
        model.addAttribute("databases", List.of(
                row("name", "운영 원본", "role", "SOURCE", "address", "source-postgres:15432/source", "username", "tablelink", "by", null, "at", null),
                row("name", "분석 대상", "role", "TARGET", "address", "localhost:35432/target", "username", "tablelink", "by", null, "at", null),
                row("name", "주문 대상", "role", "TARGET", "address", "localhost:35432/orders", "username", "tablelink", "by", "이관리", "at", "2026-12-27 09:40")));
        return "preview/registered";
    }
}
