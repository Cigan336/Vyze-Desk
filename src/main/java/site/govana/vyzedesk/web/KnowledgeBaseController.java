package site.govana.vyzedesk.web;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import site.govana.vyzedesk.domain.KnowledgeArticle;
import site.govana.vyzedesk.domain.TicketCategory;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.UserAccountRepository;
import site.govana.vyzedesk.service.KnowledgeBaseService;

import java.security.Principal;
import java.util.HashSet;
import java.util.Set;

@Controller
@RequestMapping("/kb")
public class KnowledgeBaseController {

    private final KnowledgeBaseService kbService;
    private final UserAccountRepository userRepo;

    public KnowledgeBaseController(KnowledgeBaseService kbService, UserAccountRepository userRepo) {
        this.kbService = kbService;
        this.userRepo = userRepo;
    }

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) TicketCategory category,
                       Model model) {
        model.addAttribute("articles", kbService.listAll(q, category));
        model.addAttribute("categories", TicketCategory.values());
        model.addAttribute("query", q != null ? q : "");
        model.addAttribute("selectedCategory", category);
        return "kb/list";
    }

    @GetMapping("/suggest")
    public String suggest(@RequestParam(required = false) String title,
                          @RequestParam(required = false) TicketCategory category,
                          Model model) {
        model.addAttribute("suggestions", kbService.suggestForTicket(title, category));
        return "fragments/kb :: suggestions";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("article", kbService.getById(id));
        return "kb/detail";
    }

    @PostMapping
    public String create(@RequestParam String title,
                         @RequestParam TicketCategory category,
                         @RequestParam String content,
                         @RequestParam(required = false) String keywords,
                         Principal principal,
                         RedirectAttributes ra) {
        UserAccount author = findUser(principal);
        try {
            KnowledgeArticle article = kbService.createArticle(title, category, content, keywords, author);
            ra.addFlashAttribute("success", "Статья «" + article.getTitle() + "» опубликована в Базе знаний.");
            return "redirect:/kb/" + article.getId();
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
            return "redirect:/kb";
        }
    }

    @PostMapping("/from-ticket/{ticketId}")
    public String createFromTicket(@PathVariable Long ticketId, Principal principal, RedirectAttributes ra) {
        UserAccount author = findUser(principal);
        try {
            KnowledgeArticle article = kbService.createFromTicket(ticketId, author);
            ra.addFlashAttribute("success", "Создана статья Базы знаний из решённой заявки.");
            return "redirect:/kb/" + article.getId();
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
            return "redirect:/tickets/" + ticketId;
        }
    }

    @PostMapping("/{id}/helpful")
    @SuppressWarnings("unchecked")
    public String helpful(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        Set<Long> voted = (Set<Long>) session.getAttribute("kbHelpfulVoted");
        if (voted == null) {
            voted = new HashSet<>();
        }
        if (voted.contains(id)) {
            ra.addFlashAttribute("success", "Вы уже оценили эту статью.");
            return "redirect:/kb/" + id;
        }
        kbService.markHelpful(id);
        voted.add(id);
        session.setAttribute("kbHelpfulVoted", voted);
        ra.addFlashAttribute("success", "Спасибо за отзыв — это помогает улучшать базу знаний!");
        return "redirect:/kb/" + id;
    }

    private UserAccount findUser(Principal principal) {
        return principal != null ? userRepo.findByUsername(principal.getName()).orElse(null) : null;
    }
}
