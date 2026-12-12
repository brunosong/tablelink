package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

// 등록된 DB 화면 미리 보기 (docs/ui/database-screens.md)
@Controller
class DatabasePreviewController {

    @GetMapping("/preview/databases")
    String list(Model model) {
        model.addAttribute("databases", Samples.databases());
        return "databases/list";
    }

    // result: 연결 시험 결과를 고른다 (없음, ok, fail)
    @GetMapping("/preview/databases/new")
    String newForm(@RequestParam(required = false) String result, Model model) {
        model.addAttribute("result", result);
        return "databases/new";
    }
}
