package com.brunosong.tablelink.operator.web;

import com.brunosong.tablelink.operator.application.port.in.FindOperators;
import com.brunosong.tablelink.operator.application.port.in.RegisterOperator;
import com.brunosong.tablelink.operator.domain.Operator;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// 화면 (docs/ui/operator-screens.md)
@Controller
class OperatorPageController {

    private final FindOperators findOperators;
    private final RegisterOperator registerOperator;

    OperatorPageController(FindOperators findOperators, RegisterOperator registerOperator) {
        this.findOperators = findOperators;
        this.registerOperator = registerOperator;
    }

    @GetMapping("/operators")
    String list(Model model) {
        model.addAttribute("operators", findOperators.findAll());
        return "operators/list";
    }

    @GetMapping("/operators/new")
    String newForm(Model model) {
        model.addAttribute("form", new OperatorForm(null, null, null));
        return "operators/new";
    }

    // 되면 목록으로 보낸다(PRG). 안 되면 같은 화면에 이유를 보이고 이름과 아이디는 그대로 둔다
    @PostMapping("/operators/new")
    String register(@ModelAttribute("form") OperatorForm form, Model model, RedirectAttributes redirect) {
        try {
            Operator saved = registerOperator.register(form.name(), form.loginId(), form.password());
            redirect.addFlashAttribute("message", "등록했다: " + saved.getName() + " (" + saved.getLoginId() + ")");
            return "redirect:/operators";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return "operators/new";
        }
    }
}
