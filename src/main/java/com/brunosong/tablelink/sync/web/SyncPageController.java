package com.brunosong.tablelink.sync.web;

import com.brunosong.tablelink.database.CatalogUnavailableException;
import com.brunosong.tablelink.sync.ColumnMapping;
import com.brunosong.tablelink.sync.application.port.in.ControlSync;
import com.brunosong.tablelink.sync.application.port.in.CreateSync;
import com.brunosong.tablelink.sync.application.port.in.FindSyncs;
import com.brunosong.tablelink.sync.application.port.in.FindTableChoices;
import com.brunosong.tablelink.sync.application.port.in.TableChoices;
import com.brunosong.tablelink.sync.application.port.in.TableChoices.TableChoice;
import com.brunosong.tablelink.sync.application.port.in.TableChoices.TableList;
import com.brunosong.tablelink.sync.domain.Sync;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// 화면 (docs/ui/sync-screens.md). REST 컨트롤러와 같은 포트를 부르고 규칙은 갖지 않는다
// 버튼은 폼 POST 이고, 끝나면 목록으로 되돌려 보낸다(PRG). 새로고침해도 다시 눌리지 않는다
@Controller
class SyncPageController {

    private final FindSyncs findSyncs;
    private final ControlSync controlSync;
    private final FindTableChoices findTableChoices;
    private final CreateSync createSync;

    SyncPageController(FindSyncs findSyncs, ControlSync controlSync, FindTableChoices findTableChoices,
                       CreateSync createSync) {
        this.findSyncs = findSyncs;
        this.controlSync = controlSync;
        this.findTableChoices = findTableChoices;
        this.createSync = createSync;
    }

    // 동기화 목록
    @GetMapping("/syncs")
    String list(Model model) {
        model.addAttribute("syncs", findSyncs.findAll());
        return "syncs/list";
    }

    // 동기화 만들기: 등록된 DB 에서 테이블과 컬럼 매핑을 고른다 (docs/system/table-pick.md). 고를 때마다 고른 값을 주소에 붙여 다시 연다
    // 테이블은 "스키마.이름" 으로 받는다. DB 를 바꿔 목록에 없는 테이블이 되면 고르지 않은 것으로 본다
    @GetMapping("/syncs/new")
    String pick(@RequestParam(required = false) Long sourceDb, @RequestParam(required = false) Long targetDb,
                @RequestParam(required = false) String sourceTable, @RequestParam(required = false) String targetTable,
                Model model) {
        TableChoices choices = findTableChoices.find(sourceDb, targetDb);
        model.addAttribute("choices", choices);
        model.addAttribute("sourceDb", sourceDb);
        model.addAttribute("targetDb", targetDb);
        model.addAttribute("source", picked(choices.sourceTables(), sourceTable).orElse(null));
        model.addAttribute("target", picked(choices.targetTables(), targetTable).orElse(null));
        return "syncs/new";
    }

    // 고를 수 있는 테이블 중에서만 고른다. 꺼진 테이블을 주소로 보내도 고르지 않은 것이 된다
    private static Optional<TableChoice> picked(TableList tables, String key) {
        return tables.tables().stream()
                .filter(choice -> choice.reason() == null)
                .filter(choice -> (choice.table().schema() + "." + choice.table().name()).equals(key))
                .findFirst();
    }

    // 만들기. 매핑 줄을 짝지어 유스케이스에 넘긴다. 검사는 유스케이스와 도메인이 한다
    // 성공하면 목록으로 보낸다(PRG). 실패하면 같은 화면을 다시 그리고, 이유와 운영자가 고른 매핑을 그대로 둔다
    @PostMapping("/syncs/new")
    String create(@RequestParam Long sourceDb, @RequestParam Long targetDb,
                  @RequestParam String sourceTable, @RequestParam String targetTable,
                  @RequestParam List<String> sourceColumn, @RequestParam List<String> targetColumn,
                  Model model, RedirectAttributes redirect) {
        List<ColumnMapping> columnMappings = new ArrayList<>();
        for (int i = 0; i < sourceColumn.size(); i++) {
            if (!targetColumn.get(i).isEmpty()) {   // "받지 않음" 줄은 뺀다
                columnMappings.add(new ColumnMapping(sourceColumn.get(i), targetColumn.get(i)));
            }
        }
        try {
            Sync sync = createSync.create(sourceDb, sourceTable, targetDb, targetTable, columnMappings);
            redirect.addFlashAttribute("message", "동기화 " + sync.getId() + " — 만들었다");
            return "redirect:/syncs";
        } catch (IllegalArgumentException | CatalogUnavailableException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("chosen", targetColumn);
            return pick(sourceDb, targetDb, sourceTable, targetTable, model);   // 고르기 화면을 같은 값으로 다시 그린다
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

    // 동기화 하나 (docs/ui/operation-screens.md 1장)
    @GetMapping("/syncs/{id}")
    String detail(@PathVariable Long id, Model model) {
        model.addAttribute("detail", findSyncs.find(id));
        return "syncs/detail";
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
