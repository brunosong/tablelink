package com.brunosong.tablelink.operation.web;

import com.brunosong.tablelink.operation.application.port.in.FindRejectedChanges;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

// 거절된 변경 화면 (docs/ui/operation-screens.md). 들어오는 포트를 부르고 규칙은 갖지 않는다
@Controller
class RejectedChangePageController {

    private final FindRejectedChanges findRejectedChanges;
    private final JsonMapper jsonMapper;

    RejectedChangePageController(FindRejectedChanges findRejectedChanges, JsonMapper jsonMapper) {
        this.findRejectedChanges = findRejectedChanges;
        this.jsonMapper = jsonMapper;
    }

    // 거절된 변경 목록, 최근 것부터
    @GetMapping("/rejected-changes")
    String list(Model model) {
        model.addAttribute("rejected", findRejectedChanges.findAll());
        return "rejected-changes/list";
    }

    // 거절된 변경 하나. 없는 번호면 404
    @GetMapping("/rejected-changes/{id}")
    String detail(@PathVariable Long id, Model model) {
        RejectedChange r = findRejectedChanges.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "없는 거절된 변경이다: " + id));
        model.addAttribute("r", r);
        // 받은 메시지는 한 줄 JSON 이라 읽기 좋게 줄을 나눠 보인다. 모양(Debezium)은 모른다
        model.addAttribute("key", pretty(r.getKey()));
        model.addAttribute("value", pretty(r.getValue()));
        return "rejected-changes/detail";
    }

    private String pretty(String json) {
        return jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(jsonMapper.readTree(json));
    }
}
