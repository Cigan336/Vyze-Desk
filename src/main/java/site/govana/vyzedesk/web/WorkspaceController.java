package site.govana.vyzedesk.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import site.govana.vyzedesk.domain.Role;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketStatus;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/workspace")
public class WorkspaceController {

    private final TicketRepository ticketRepo;
    private final UserAccountRepository userRepo;

    public WorkspaceController(TicketRepository ticketRepo, UserAccountRepository userRepo) {
        this.ticketRepo = ticketRepo;
        this.userRepo = userRepo;
    }

    @GetMapping
    public String board(@RequestParam(required = false, defaultValue = "false") boolean mine,
                        Principal principal,
                        Model model) {
        UserAccount me = principal != null ? userRepo.findByUsername(principal.getName()).orElse(null) : null;
        boolean isEmployee = me != null && me.getRole() == Role.EMPLOYEE;

        List<Ticket> tickets = isEmployee
                ? ticketRepo.findByRequesterOrderByCreatedAtDesc(me)
                : ticketRepo.findAllByOrderByCreatedAtDesc();

        if (!isEmployee && mine && me != null) {
            tickets = tickets.stream()
                    .filter(t -> t.getAssignee() != null && t.getAssignee().getId().equals(me.getId()))
                    .toList();
        }

        List<Ticket> colNew = tickets.stream().filter(t -> t.getStatus() == TicketStatus.NEW).toList();
        List<Ticket> colInProgress = tickets.stream().filter(t -> t.getStatus() == TicketStatus.IN_PROGRESS).toList();
        List<Ticket> colAttention = tickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.WAITING_USER || t.getStatus() == TicketStatus.ESCALATED)
                .toList();
        List<Ticket> colDone = tickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.RESOLVED || t.getStatus() == TicketStatus.CLOSED)
                .toList();

        int total = tickets.size();
        int donePercent = total == 0 ? 0 : (int) Math.round((colDone.size() * 100.0) / total);

        model.addAttribute("colNew", colNew);
        model.addAttribute("colInProgress", colInProgress);
        model.addAttribute("colAttention", colAttention);
        model.addAttribute("colDone", colDone);
        model.addAttribute("totalCount", total);
        model.addAttribute("doneCount", colDone.size());
        model.addAttribute("donePercent", donePercent);
        model.addAttribute("mineOnly", mine);
        return "workspace/board";
    }
}
