package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.sync.application.port.in.ControlSync;
import com.brunosong.tablelink.sync.application.port.in.CreateSync;
import com.brunosong.tablelink.sync.application.port.in.FindSyncs;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 화면 (docs/ui/sync-screens.md). REST 컨트롤러와 같은 포트를 부르고 규칙은 갖지 않는다
// 버튼은 폼 POST 이고, 끝나면 목록으로 되돌려 보낸다(PRG). 새로고침해도 다시 눌리지 않는다
@Controller
class SyncPageController {

    private final FindSyncs findSyncs;
    private final CreateSync createSync;
    private final ControlSync controlSync;

    SyncPageController(FindSyncs findSyncs, CreateSync createSync, ControlSync controlSync) {
        this.findSyncs = findSyncs;
        this.createSync = createSync;
        this.controlSync = controlSync;
    }

    // 동기화 목록
    @GetMapping("/syncs")
    String list(Model model) {
        model.addAttribute("syncs", findSyncs.findAll());
        return "syncs/list";
    }

    // 동기화 만들기 화면
    @GetMapping("/syncs/new")
    String newForm(Model model) {
        model.addAttribute("form", SyncForm.empty());
        return "syncs/new";
    }

    // 만들면 목록으로. 규칙에 걸리면(400 과 같은 경우) 입력을 그대로 두고 이유를 폼 아래에 보인다
    @PostMapping("/syncs")
    String create(@ModelAttribute("form") SyncForm form, Model model, RedirectAttributes redirect) {
        try {
            Long id = createSync.create(form.sourceTable(), form.targetTable(),
                    form.targetKeyColumn(), form.columnMappings()).getId();
            redirect.addFlashAttribute("message", "동기화 " + id + " — 만들었다. 칸 매핑을 보고 시작을 누른다");
            return "redirect:/syncs";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return "syncs/new";
        }
    }

    @PostMapping("/syncs/{id}/start")
    String start(@PathVariable Long id, RedirectAttributes redirect) {
        return run(() -> controlSync.start(id), "동기화 " + id + " — 시작했다", redirect);
    }

    @PostMapping("/syncs/{id}/pause")
    String pause(@PathVariable Long id, RedirectAttributes redirect) {
        return run(() -> controlSync.pause(id), "동기화 " + id + " — 멈췄다", redirect);
    }

    @PostMapping("/syncs/{id}/resume")
    String resume(@PathVariable Long id, RedirectAttributes redirect) {
        return run(() -> controlSync.resume(id), "동기화 " + id + " — 다시 시작했다", redirect);
    }

    // HTML 폼은 DELETE 를 보낼 수 없어서 POST 로 받는다
    @PostMapping("/syncs/{id}/delete")
    String delete(@PathVariable Long id, RedirectAttributes redirect) {
        return run(() -> controlSync.delete(id), "동기화 " + id + " — 지웠다", redirect);
    }

    // 성공이든 실패든 목록으로 돌아가 맨 위에 한 줄을 보인다. 실패 이유는 도메인이 준 말 그대로다
    private String run(Runnable action, String done, RedirectAttributes redirect) {
        try {
            action.run();
            redirect.addFlashAttribute("message", done);
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/syncs";
    }
}
