package com.brunosong.tablelink.operation.web;

import com.brunosong.tablelink.operation.application.port.in.FindRejectedChanges;
import com.brunosong.tablelink.operation.application.port.in.RetryRejectedChange;
import com.brunosong.tablelink.operation.domain.RejectedChange;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// 거절된 변경 화면 (docs/ui/operation-screens.md). 들어오는 포트를 부르고 규칙은 갖지 않는다
@Controller
class RejectedChangePageController {

    private final FindRejectedChanges findRejectedChanges;
    private final RetryRejectedChange retryRejectedChange;
    private final JsonMapper jsonMapper;

    RejectedChangePageController(FindRejectedChanges findRejectedChanges, RetryRejectedChange retryRejectedChange,
                                 JsonMapper jsonMapper) {
        this.findRejectedChanges = findRejectedChanges;
        this.retryRejectedChange = retryRejectedChange;
        this.jsonMapper = jsonMapper;
    }

    // 거절된 변경 목록, 최근 것부터. 처음에는 남은 것만 보인다 (operation-screens.md)
    // tab: LEFT 남음, RETRIED 다시 넣음, ALL 모두. 몇 개 안 되는 줄을 보이기만 하는 거름이라 화면이 나눈다
    @GetMapping("/rejected-changes")
    String list(@RequestParam(defaultValue = "LEFT") String tab, Model model) {
        List<RejectedChange> all = findRejectedChanges.findAll();
        Map<RejectedChange.Status, Long> counts = all.stream()
                .collect(Collectors.groupingBy(RejectedChange::getStatus, Collectors.counting()));
        model.addAttribute("tab", tab);
        model.addAttribute("countAll", all.size());
        model.addAttribute("countLeft", counts.getOrDefault(RejectedChange.Status.LEFT, 0L));
        model.addAttribute("countRetried", counts.getOrDefault(RejectedChange.Status.RETRIED, 0L));
        model.addAttribute("rejected", all.stream()
                .filter(r -> tab.equals("ALL") || r.getStatus().name().equals(tab))
                .toList());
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

    // 다시 넣기. 하나 보기로 돌아가 무엇을 했는지 한 줄을 보인다. 운영자가 다음에 볼 것이 경우마다 다르다
    @PostMapping("/rejected-changes/{id}/retry")
    String retry(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            String done = switch (retryRejectedChange.retry(id)) {
                case REREAD_REQUESTED -> "원본을 다시 읽게 했다. 잠시 뒤 대상에 반영된다";
                case DELETED_FROM_TARGET -> "원본에 없어서 대상에서 지웠다";
            };
            redirect.addFlashAttribute("message", done);
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("error", e.getMessage());   // 이유는 유스케이스가 준 말 그대로
        }
        return "redirect:/rejected-changes/" + id;
    }

    private String pretty(String json) {
        return jsonMapper.writerWithDefaultPrettyPrinter().writeValueAsString(jsonMapper.readTree(json));
    }
}
