package com.brunosong.tablelink.database.web;

import com.brunosong.tablelink.database.application.port.in.FindDatabases;
import com.brunosong.tablelink.database.application.port.in.ProbeDatabase;
import com.brunosong.tablelink.database.application.port.in.RegisterDatabase;
import com.brunosong.tablelink.database.domain.Database;
import com.brunosong.tablelink.database.domain.DatabaseRole;
import com.brunosong.tablelink.database.domain.ProbeItem;
import com.brunosong.tablelink.database.domain.ProbeResult;
import com.brunosong.tablelink.operator.LoginOperatorId;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

// 화면 (docs/ui/database-screens.md). REST 컨트롤러와 같은 포트를 부르고 규칙은 갖지 않는다
@Controller
class DatabasePageController {

    private final FindDatabases findDatabases;
    private final ProbeDatabase probeDatabase;
    private final RegisterDatabase registerDatabase;

    DatabasePageController(FindDatabases findDatabases, ProbeDatabase probeDatabase,
                           RegisterDatabase registerDatabase) {
        this.findDatabases = findDatabases;
        this.probeDatabase = probeDatabase;
        this.registerDatabase = registerDatabase;
    }

    // 등록된 DB 목록. 비밀번호는 앱 DB 에 없어서 보일 일이 없다
    @GetMapping("/databases")
    String list(Model model) {
        model.addAttribute("databases", findDatabases.findAll());
        return "databases/list";
    }

    // DB 등록 화면
    @GetMapping("/databases/new")
    String newForm(Model model) {
        model.addAttribute("form", DatabaseForm.empty());
        return "databases/new";
    }

    // 연결 시험. 결과는 같은 화면 아래에 줄마다 ✓ / ✕ / 시험 못 함 으로 보인다
    @PostMapping("/databases/new/test")
    String test(@ModelAttribute("form") DatabaseForm form, Model model) {
        try {
            int port = form.port() == null ? 0 : form.port();
            ProbeResult result = probeDatabase.probe(form.name(), form.role(), form.kind(),
                    form.host(), port, form.dbname(), form.username(), form.password());
            model.addAttribute("passed", result.passed());
            model.addAttribute("rows", rows(form.role(), result));
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());   // 예: 원본 MySQL
        }
        return "databases/new";
    }

    // 등록. 유스케이스가 연결 시험을 다시 해서 통과해야 저장한다
    // 되면 같은 화면으로 돌아가 한 줄을 보인다(PRG). 새로고침해도 다시 등록되지 않는다
    @PostMapping("/databases/new")
    String register(@ModelAttribute("form") DatabaseForm form, @LoginOperatorId Long operatorId, Model model, RedirectAttributes redirect) {
        try {
            int port = form.port() == null ? 0 : form.port();
            Database saved = registerDatabase.register(form.name(), form.role(), form.kind(),
                    form.host(), port, form.dbname(), form.username(), form.password(), operatorId);
            redirect.addFlashAttribute("message", "등록했다: " + saved.getName() + " (id " + saved.getId() + ")");
            return "redirect:/databases/new";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());   // 예: 연결 시험을 통과하지 못했다: CONNECT
            return "databases/new";
        }
    }

    // 화면에 보일 줄. 접속이 안 되면 결과에 한 줄뿐이라, 보려던 나머지는 "시험 못 함" 으로 채운다
    private static List<ProbeRow> rows(DatabaseRole role, ProbeResult result) {
        List<ProbeItem> items = role == DatabaseRole.SOURCE
                ? List.of(ProbeItem.CONNECT, ProbeItem.WAL_LEVEL, ProbeItem.REPLICATION, ProbeItem.TABLES)
                : List.of(ProbeItem.CONNECT, ProbeItem.TABLES);
        return items.stream()
                .map(item -> result.checks().stream()
                        .filter(check -> check.item() == item)
                        .findFirst()
                        .map(check -> new ProbeRow(label(item), check.passed() ? "pass" : "fail", check.reason()))
                        .orElse(new ProbeRow(label(item), "skip", "접속부터 안 돼서 시험하지 못했다")))
                .toList();
    }

    private static String label(ProbeItem item) {
        return switch (item) {
            case CONNECT -> "접속한다";
            case WAL_LEVEL -> "wal_level 이 logical 이다";
            case REPLICATION -> "사용자에게 복제 권한(REPLICATION)이 있다";
            case TABLES -> "읽을 수 있는 테이블이 있다";
        };
    }

    record ProbeRow(String label, String state, String reason) {
    }
}
