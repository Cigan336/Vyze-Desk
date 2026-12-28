package site.govana.vyzedesk.web;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.repository.TicketEventRepository;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;
import site.govana.vyzedesk.service.AttachmentService;
import site.govana.vyzedesk.service.AutoDispatchService;
import site.govana.vyzedesk.service.TicketChatService;
import site.govana.vyzedesk.service.TicketWorkflowService;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Controller
@RequestMapping("/tickets")
public class TicketController {

    private final TicketRepository ticketRepo;
    private final TicketEventRepository eventRepo;
    private final AssetRepository assetRepo;
    private final UserAccountRepository userRepo;
    private final AutoDispatchService autoDispatchService;
    private final TicketWorkflowService workflowService;
    private final TicketChatService chatService;
    private final AttachmentService attachmentService;

    public TicketController(TicketRepository ticketRepo,
                            TicketEventRepository eventRepo,
                            AssetRepository assetRepo,
                            UserAccountRepository userRepo,
                            AutoDispatchService autoDispatchService,
                            TicketWorkflowService workflowService,
                            TicketChatService chatService,
                            AttachmentService attachmentService) {
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
        this.assetRepo = assetRepo;
        this.userRepo = userRepo;
        this.autoDispatchService = autoDispatchService;
        this.workflowService = workflowService;
        this.chatService = chatService;
        this.attachmentService = attachmentService;
    }

    @GetMapping
    public String list(@RequestParam(required = false) TicketStatus status,
                       @RequestParam(required = false) LineLevel line,
                       @RequestParam(required = false) TicketPriority priority,
                       @RequestParam(required = false) String q,
                       @RequestParam(required = false, defaultValue = "false") boolean mine,
                       Principal principal,
                       Model model) {
        UserAccount me = findUser(principal);
        List<Ticket> baseTickets = (me != null && me.getRole() == Role.EMPLOYEE)
                ? ticketRepo.findByRequesterOrderByCreatedAtDesc(me)
                : ticketRepo.findAllByOrderByCreatedAtDesc();

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        statusCounts.put("ALL", (long) baseTickets.size());
        for (TicketStatus s : TicketStatus.values()) {
            long count = baseTickets.stream().filter(t -> t.getStatus() == s).count();
            statusCounts.put(s.name(), count);
        }

        long totalBaseCount = baseTickets.size();
        long openBaseCount = baseTickets.stream().filter(t -> t.getStatus().isOpen()).count();
        long inProgressCount = baseTickets.stream()
                .filter(t -> t.getStatus() == TicketStatus.IN_PROGRESS
                        || t.getStatus() == TicketStatus.WAITING_USER
                        || t.getStatus() == TicketStatus.ESCALATED)
                .count();
        long proactiveBaseCount = baseTickets.stream()
                .filter(t -> t.getSource() == TicketSource.PROACTIVE_MONITORING)
                .count();

        List<Ticket> tickets = baseTickets;
        if (status != null) {
            tickets = tickets.stream().filter(t -> t.getStatus() == status).toList();
        }
        if (line != null) {
            tickets = tickets.stream().filter(t -> t.getLineLevel() == line).toList();
        }
        if (priority != null) {
            tickets = tickets.stream().filter(t -> t.getPriority() == priority).toList();
        }
        if (mine && me != null) {
            tickets = tickets.stream()
                    .filter(t -> (t.getAssignee() != null && t.getAssignee().getId().equals(me.getId()))
                            || (t.getRequester() != null && t.getRequester().getId().equals(me.getId())))
                    .toList();
        }
        if (q != null && !q.isBlank()) {
            String needle = q.trim().toLowerCase(Locale.ROOT);
            tickets = tickets.stream().filter(t -> matchesQuery(t, needle)).toList();
        }

        model.addAttribute("tickets", tickets);
        model.addAttribute("openCount", openBaseCount);
        model.addAttribute("inProgressCount", inProgressCount);
        model.addAttribute("proactiveCount", proactiveBaseCount);
        model.addAttribute("totalBaseCount", totalBaseCount);
        model.addAttribute("statusCounts", statusCounts);
        model.addAttribute("searchQuery", q != null ? q : "");
        model.addAttribute("statuses", TicketStatus.values());
        model.addAttribute("lines", LineLevel.values());
        model.addAttribute("priorities", TicketPriority.values());
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedLine", line);
        model.addAttribute("selectedPriority", priority);
        model.addAttribute("mineOnly", mine);
        return "tickets/list";
    }

    @GetMapping("/new")
    public String createForm(Principal principal, Model model) {
        UserAccount me = findUser(principal);
        List<Asset> myAssets = me != null ? assetRepo.findByOwnerOrderByAssetTypeAsc(me) : List.of();
        model.addAttribute("categories", TicketCategory.values());
        model.addAttribute("myAsset", myAssets.isEmpty() ? null : myAssets.getFirst());
        return "tickets/create";
    }

    @PostMapping
    public String create(@RequestParam String title,
                         @RequestParam String description,
                         @RequestParam TicketCategory category,
                         @RequestParam(value = "file", required = false) MultipartFile file,
                         Principal principal,
                         RedirectAttributes ra) {
        UserAccount me = findUser(principal);
        String cleanTitle = title != null ? title.trim() : "";
        String cleanDesc = description != null ? description.trim() : "";
        if (cleanTitle.isBlank() || cleanDesc.isBlank()) {
            ra.addFlashAttribute("error", "Заполните тему и описание проблемы.");
            return "redirect:/tickets/new";
        }
        if (cleanTitle.length() > 180) {
            ra.addFlashAttribute("error", "Тема заявки не должна превышать 180 символов.");
            return "redirect:/tickets/new";
        }
        if (cleanDesc.length() > 2000) {
            ra.addFlashAttribute("error", "Описание проблемы не должно превышать 2000 символов.");
            return "redirect:/tickets/new";
        }
        Ticket ticket = autoDispatchService.createUserTicket(me, cleanTitle, cleanDesc, category, null);
        if (file != null && !file.isEmpty()) {
            try {
                attachmentService.store(ticket, null, me, file);
            } catch (RuntimeException ex) {
                ra.addFlashAttribute("error", "Заявка создана, но файл не прикреплён: " + ex.getMessage());
            }
        }
        ra.addFlashAttribute("success", "Создана заявка " + ticket.getTicketNumber()
                + " — специалист подключится к чату после принятия обращения.");
        return "redirect:/tickets/" + ticket.getId();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Principal principal, Model model) {
        UserAccount me = findUser(principal);
        Ticket ticket = workflowService.getTicket(id);
        enforceTicketAccess(ticket, me);
        model.addAttribute("ticket", ticket);
        model.addAttribute("events", eventRepo.findByTicketOrderByCreatedAtAsc(ticket));
        model.addAttribute("chatMessages", chatService.getMessages(id, me));
        model.addAttribute("canSendChat", chatService.canSendMessage(ticket, me));
        model.addAttribute("attachments", attachmentService.getTicketOnlyAttachments(ticket));
        model.addAttribute("chatAttachments", attachmentService.getChatAttachmentsMap(ticket));
        return "tickets/detail";
    }

    @GetMapping("/{id}/drawer")
    public String drawer(@PathVariable Long id,
                         @RequestParam(required = false, defaultValue = "tickets") String returnTo,
                         Principal principal,
                         Model model) {
        UserAccount me = findUser(principal);
        Ticket ticket = workflowService.getTicket(id);
        enforceTicketAccess(ticket, me);
        int stepIndex = switch (ticket.getStatus()) {
            case NEW -> 0;
            case IN_PROGRESS -> 1;
            case WAITING_USER, ESCALATED -> 2;
            case RESOLVED -> 3;
            case CLOSED -> 4;
        };
        model.addAttribute("ticket", ticket);
        model.addAttribute("events", eventRepo.findByTicketOrderByCreatedAtAsc(ticket));
        model.addAttribute("chatMessages", chatService.getMessages(id, me));
        model.addAttribute("canSendChat", chatService.canSendMessage(ticket, me));
        model.addAttribute("attachments", attachmentService.getTicketOnlyAttachments(ticket));
        model.addAttribute("chatAttachments", attachmentService.getChatAttachmentsMap(ticket));
        model.addAttribute("stepIndex", stepIndex);
        model.addAttribute("returnTo", returnTo);
        return "fragments/ticket-drawer :: drawerContent";
    }

    @GetMapping("/{id}/chat")
    public String chatMessages(@PathVariable Long id, Principal principal, Model model) {
        UserAccount me = findUser(principal);
        Ticket ticket = workflowService.getTicket(id);
        enforceTicketAccess(ticket, me);
        model.addAttribute("chatMessages", chatService.getMessages(id, me));
        model.addAttribute("chatAttachments", attachmentService.getChatAttachmentsMap(ticket));
        return "fragments/chat :: chatBody";
    }

    @PostMapping("/{id}/chat")
    public String sendChatMessage(@PathVariable Long id,
                                  @RequestParam(value = "content", required = false, defaultValue = "") String content,
                                  @RequestParam(value = "file", required = false) MultipartFile file,
                                  @RequestHeader(value = "HX-Request", required = false) String hxRequest,
                                  Principal principal,
                                  RedirectAttributes ra,
                                  Model model) {
        UserAccount me = findUser(principal);
        Ticket ticket = workflowService.getTicket(id);
        enforceTicketAccess(ticket, me);
        try {
            boolean hasFile = file != null && !file.isEmpty();
            String effectiveText = (content == null || content.isBlank()) && hasFile
                    ? "Вложение: " + file.getOriginalFilename()
                    : content;
            ChatMessage msg = chatService.sendMessage(id, me, effectiveText);
            if (hasFile) {
                attachmentService.store(ticket, msg, me, file);
            }
        } catch (RuntimeException ex) {
            if (hxRequest == null) {
                ra.addFlashAttribute("error", ex.getMessage());
                return "redirect:/tickets/" + id;
            }
            model.addAttribute("chatError", ex.getMessage());
        }
        if (hxRequest != null) {
            model.addAttribute("chatMessages", chatService.getMessages(id, me));
            model.addAttribute("chatAttachments", attachmentService.getChatAttachmentsMap(ticket));
            return "fragments/chat :: chatBody";
        }
        return "redirect:/tickets/" + id;
    }

    @PostMapping("/{id}/take")
    public String take(@PathVariable Long id,
                       @RequestParam(required = false) String returnTo,
                       Principal principal,
                       RedirectAttributes ra) {
        try {
            workflowService.takeInProgress(id, findUser(principal));
            ra.addFlashAttribute("success", "Заявка взята в работу.");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return redirectAfterAction(id, returnTo);
    }

    @PostMapping("/{id}/comment")
    public String comment(@PathVariable Long id,
                          @RequestParam String text,
                          @RequestParam(required = false, defaultValue = "0") Integer minutesSpent,
                          @RequestParam(required = false) String returnTo,
                          Principal principal,
                          RedirectAttributes ra) {
        try {
            workflowService.addComment(id, findUser(principal), text, minutesSpent);
            ra.addFlashAttribute("success", "Комментарий добавлен.");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return redirectAfterAction(id, returnTo);
    }

    @PostMapping("/{id}/escalate")
    public String escalate(@PathVariable Long id,
                           @RequestParam(required = false) String reason,
                           @RequestParam(required = false) String returnTo,
                           Principal principal,
                           RedirectAttributes ra) {
        try {
            Ticket t = workflowService.escalateToL3(id, findUser(principal), reason);
            ra.addFlashAttribute("success", "Заявка эскалирована на L3 ("
                    + (t.getAssignee() != null ? t.getAssignee().getFullName() : "очередь L3") + ").");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return redirectAfterAction(id, returnTo);
    }

    @PostMapping("/{id}/wait-user")
    public String waitUser(@PathVariable Long id,
                           @RequestParam(required = false) String question,
                           @RequestParam(required = false) String returnTo,
                           Principal principal,
                           RedirectAttributes ra) {
        try {
            workflowService.markWaitingUser(id, findUser(principal), question);
            ra.addFlashAttribute("success", "Таймер SLA поставлен на паузу. Ожидается ответ сотрудника в чате.");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return redirectAfterAction(id, returnTo);
    }

    @PostMapping("/{id}/resolve")
    public String resolve(@PathVariable Long id,
                          @RequestParam(required = false) String note,
                          @RequestParam(required = false, defaultValue = "0") Integer minutesSpent,
                          @RequestParam(required = false) String returnTo,
                          Principal principal,
                          RedirectAttributes ra) {
        try {
            workflowService.resolveTicket(id, findUser(principal), note, minutesSpent);
            ra.addFlashAttribute("success", "Заявка отмечена как решённая. Ожидает оценки CSAT от сотрудника.");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return redirectAfterAction(id, returnTo);
    }

    @PostMapping("/{id}/csat")
    public String csat(@PathVariable Long id,
                       @RequestParam int rating,
                       @RequestParam(required = false) String comment,
                       @RequestParam(required = false) String returnTo,
                       Principal principal,
                       RedirectAttributes ra) {
        UserAccount me = findUser(principal);
        Ticket ticket = workflowService.getTicket(id);
        enforceTicketAccess(ticket, me);
        try {
            workflowService.submitCsat(id, me, rating, comment);
            ra.addFlashAttribute("success", "Спасибо! Ваша оценка CSAT (" + rating + "/5) сохранена, заявка закрыта.");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return redirectAfterAction(id, returnTo);
    }

    private String redirectAfterAction(Long id, String returnTo) {
        if ("tickets".equals(returnTo)) {
            return "redirect:/tickets?open=" + id;
        }
        if ("workspace".equals(returnTo)) {
            return "redirect:/workspace?open=" + id;
        }
        return "redirect:/tickets/" + id;
    }

    private boolean matchesQuery(Ticket t, String needle) {
        if (t.getTicketNumber() != null && t.getTicketNumber().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (t.getTitle() != null && t.getTitle().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (t.getDescription() != null && t.getDescription().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (t.getAsset() != null && t.getAsset().getInventoryCode() != null
                && t.getAsset().getInventoryCode().toLowerCase(Locale.ROOT).contains(needle)) return true;
        if (t.getRequester() != null && t.getRequester().getFullName() != null
                && t.getRequester().getFullName().toLowerCase(Locale.ROOT).contains(needle)) return true;
        return false;
    }

    private void enforceTicketAccess(Ticket ticket, UserAccount me) {
        if (me != null && me.getRole() == Role.EMPLOYEE) {
            if (ticket.getRequester() == null || !ticket.getRequester().getId().equals(me.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Доступ к чужой заявке запрещён.");
            }
        }
    }

    private UserAccount findUser(Principal principal) {
        if (principal == null) {
            return null;
        }
        return userRepo.findByUsername(principal.getName()).orElse(null);
    }
}
