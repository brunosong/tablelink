package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

import static com.brunosong.tablelink.preview.Samples.row;

// 운영자 화면 미리 보기 (docs/ui/operator-screens.md)
@Controller
class OperatorPreviewController {

    @GetMapping("/preview/operators")
    String list(Model model) {
        model.addAttribute("operators", List.of(
                row("name", "김운영", "loginId", "kim", "at", "2026-12-26 10:12"),
                row("name", "이관리", "loginId", "lee", "at", "2026-12-26 10:30")));
        return "operators/list";
    }

    @GetMapping("/preview/operators/new")
    String form() {
        return "operators/new";
    }
}
