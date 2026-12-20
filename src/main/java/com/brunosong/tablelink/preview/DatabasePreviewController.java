package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

// 등록된 DB 화면 미리 보기 (docs/ui/database-screens.md). 등록 화면은 진짜(/databases/new)로 옮겼다
@Controller
class DatabasePreviewController {

    @GetMapping("/preview/databases")
    String list(Model model) {
        model.addAttribute("databases", Samples.databases());
        return "databases/list";
    }
}
