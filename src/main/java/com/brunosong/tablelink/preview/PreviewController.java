package com.brunosong.tablelink.preview;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

// 미리 보기 화면 목록. 어떤 화면이 진짜로 되고 어떤 화면이 샘플인지 한눈에 본다
@Controller
class PreviewController {

    @GetMapping("/preview")
    String index() {
        return "preview/index";
    }
}
