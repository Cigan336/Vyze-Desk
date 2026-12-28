package site.govana.vyzedesk.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.service.TelegramBotService;

@Controller
@RequestMapping("/telegram-sim")
public class TelegramSimulatorController {

    private final TelegramBotService telegramBotService;

    public TelegramSimulatorController(TelegramBotService telegramBotService) {
        this.telegramBotService = telegramBotService;
    }

    @GetMapping
    public String simulator(Model model) {
        model.addAttribute("notifications", telegramBotService.getAllNotifications());
        model.addAttribute("externalConfigured", telegramBotService.isExternalTelegramConfigured());
        model.addAttribute("apiBaseUrl", telegramBotService.getApiBaseUrl());
        return "telegram/simulator";
    }

    @PostMapping("/{id}/action")
    public String handleAction(@PathVariable Long id,
                               @RequestParam String action,
                               @ModelAttribute(name = "currentUser", binding = false) UserAccount actor,
                               RedirectAttributes ra) {
        try {
            Ticket updated = telegramBotService.handleCallback(id, action, actor);
            ra.addFlashAttribute("success", "Команда Telegram выполнена: заявка " + updated.getTicketNumber()
                    + " → статус «" + updated.getStatus().getDisplayName() + "» (" + updated.getLineLevel().name() + ").");
        } catch (RuntimeException ex) {
            ra.addFlashAttribute("error", ex.getMessage());
        }
        return "redirect:/telegram-sim";
    }
}
