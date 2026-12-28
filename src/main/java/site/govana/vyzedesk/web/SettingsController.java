package site.govana.vyzedesk.web;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import site.govana.vyzedesk.domain.Role;
import site.govana.vyzedesk.domain.Specialization;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.security.Principal;

@Controller
@RequestMapping("/settings")
public class SettingsController {

    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    public SettingsController(UserAccountRepository userRepo, PasswordEncoder passwordEncoder) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public String index(@RequestParam(required = false, defaultValue = "profile") String tab, Model model) {
        String safeTab = switch (tab) {
            case "team", "notifications" -> tab;
            default -> "profile";
        };
        model.addAttribute("activeSettingsTab", safeTab);
        model.addAttribute("allUsers", userRepo.findAll());
        model.addAttribute("roles", Role.values());
        model.addAttribute("specializations", Specialization.values());
        return "settings/index";
    }

    @PostMapping("/profile")
    public String updateProfile(@RequestParam String fullName,
                                @RequestParam(required = false) String email,
                                @RequestParam(required = false) String department,
                                @RequestParam(required = false) String telegramChatId,
                                Principal principal,
                                RedirectAttributes ra) {
        if (principal == null) {
            return "redirect:/login";
        }
        if (fullName == null || fullName.isBlank()) {
            ra.addFlashAttribute("error", "Укажите полное имя.");
            return "redirect:/settings?tab=profile";
        }
        UserAccount me = userRepo.findByUsername(principal.getName()).orElseThrow();
        me.setFullName(fullName.trim());
        me.setEmail(email != null && !email.isBlank() ? email.trim() : null);
        if (department != null && !department.isBlank()) {
            me.setDepartment(department.trim());
        }
        me.setTelegramChatId(telegramChatId != null && !telegramChatId.isBlank() ? telegramChatId.trim() : null);
        userRepo.save(me);
        ra.addFlashAttribute("success", "Профиль сохранён.");
        return "redirect:/settings?tab=profile";
    }

    @PostMapping("/team/add")
    public String addTeamMember(@RequestParam String username,
                                @RequestParam String fullName,
                                @RequestParam(required = false) String email,
                                @RequestParam(required = false, defaultValue = "ИТ-отдел") String department,
                                @RequestParam Role role,
                                @RequestParam(required = false) Specialization specialization,
                                RedirectAttributes ra) {
        String login = username != null ? username.trim().toLowerCase() : "";
        if (login.isBlank() || fullName == null || fullName.isBlank()) {
            ra.addFlashAttribute("error", "Заполните логин и полное имя сотрудника.");
            return "redirect:/settings?tab=team";
        }
        if (userRepo.findByUsername(login).isPresent()) {
            ra.addFlashAttribute("error", "Пользователь с логином «" + login + "» уже существует.");
            return "redirect:/settings?tab=team";
        }
        UserAccount created = new UserAccount(
                login,
                passwordEncoder.encode("demo123"),
                fullName.trim(),
                department != null && !department.isBlank() ? department.trim() : "ИТ-отдел",
                role,
                specialization,
                null
        );
        if (email != null && !email.isBlank()) {
            created.setEmail(email.trim());
        }
        userRepo.save(created);
        ra.addFlashAttribute("success", "Участник «" + created.getFullName() + "» добавлен (пароль по умолчанию: demo123).");
        return "redirect:/settings?tab=team";
    }

    @PostMapping("/team/{id}/role")
    public String updateMemberRole(@PathVariable Long id,
                                   @RequestParam Role role,
                                   @RequestParam(required = false) Specialization specialization,
                                   Principal principal,
                                   RedirectAttributes ra) {
        UserAccount target = userRepo.findById(id).orElse(null);
        if (target == null) {
            ra.addFlashAttribute("error", "Пользователь не найден.");
            return "redirect:/settings?tab=team";
        }
        if (principal != null && target.getUsername().equals(principal.getName())) {
            ra.addFlashAttribute("error", "Нельзя изменить собственную роль.");
            return "redirect:/settings?tab=team";
        }
        target.setRole(role);
        target.setSpecialization(specialization);
        userRepo.save(target);
        ra.addFlashAttribute("success", "Роль участника «" + target.getFullName() + "» обновлена.");
        return "redirect:/settings?tab=team";
    }
}
