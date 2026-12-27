package site.govana.vyzedesk.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import site.govana.vyzedesk.domain.LineLevel;
import site.govana.vyzedesk.domain.RoutingRule;
import site.govana.vyzedesk.domain.Specialization;
import site.govana.vyzedesk.domain.TicketPriority;
import site.govana.vyzedesk.repository.RoutingRuleRepository;

@Controller
@RequestMapping("/rules")
public class RoutingRuleController {

    private final RoutingRuleRepository ruleRepo;

    public RoutingRuleController(RoutingRuleRepository ruleRepo) {
        this.ruleRepo = ruleRepo;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("rules", ruleRepo.findAll());
        model.addAttribute("lines", new LineLevel[]{LineLevel.L2, LineLevel.L3});
        model.addAttribute("specializations", Specialization.values());
        model.addAttribute("priorities", TicketPriority.values());
        return "rules/list";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id,
                         @RequestParam LineLevel targetLine,
                         @RequestParam Specialization targetSpecialization,
                         @RequestParam int slaHours,
                         @RequestParam TicketPriority defaultPriority,
                         RedirectAttributes ra) {
        RoutingRule rule = ruleRepo.findById(id).orElseThrow();
        rule.setTargetLine(targetLine);
        rule.setTargetSpecialization(targetSpecialization);
        rule.setSlaHours(Math.max(1, slaHours));
        rule.setDefaultPriority(defaultPriority);
        ruleRepo.save(rule);
        ra.addFlashAttribute("success", "Правило для категории «" + rule.getCategory().getDisplayName() + "» обновлено.");
        return "redirect:/rules";
    }
}
