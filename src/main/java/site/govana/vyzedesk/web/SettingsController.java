package site.govana.vyzedesk.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import site.govana.vyzedesk.domain.Role;
import site.govana.vyzedesk.domain.Specialization;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.security.Principal;
import java.util.List;
import java.util.regex.Pattern;

@Controller
@RequestMapping("/settings")
public class SettingsController {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-z0-9._-]{3,64}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;

    public SettingsController(UserAccountRepository userRepo, PasswordEncoder passwordEncoder) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping
    public String index(@RequestParam(required = false, defaultValue = "profile") String tab,
                        Principal principal,
                        Model model) {
        UserAccount me = principal != null ? userRepo.findByUsername(principal.getName()).orElse(null) : null;
        boolean isStaff = me != null && me.getRole().isStaff();
        if ("team".equals(tab) && !isStaff) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Раздел команды доступен только сотрудникам ИТ и руководителю.");
        }
        String safeTab = switch (tab) {
            case "team" -> "team";
            case "notifications" -> "notifications";
            default -> "profile";
        };
        model.addAttribute("activeSettingsTab", safeTab);
        model.addAttribute("allUsers", isStaff ? userRepo.findAll() : List.of());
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
        String cleanName = fullName != null ? fullName.trim() : "";
        String cleanEmail = email != null && !email.isBlank() ? email.trim() : null;
        String cleanDept = department != null && !department.isBlank() ? department.trim() : null;
        String cleanChatId = telegramChatId != null && !telegramChatId.isBlank() ? telegramChatId.trim() : null;

        if (cleanName.isBlank()) {
            ra.addFlashAttribute("error", "Укажите полное имя.");
            return "redirect:/settings?tab=profile";
        }
        if (cleanName.length() > 128
                || (cleanEmail != null && cleanEmail.length() > 128)
                || (cleanDept != null && cleanDept.length() > 128)
                || (cleanChatId != null && cleanChatId.length() > 64)) {
            ra.addFlashAttribute("error", "Превышена допустимая длина одного из полей профиля.");
            return "redirect:/settings?tab=profile";
        }
        if (cleanEmail != null && !EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            ra.addFlashAttribute("error", "Укажите корректный email.");
            return "redirect:/settings?tab=profile";
        }
        UserAccount me = userRepo.findByUsername(principal.getName()).orElseThrow();
        me.setFullName(cleanName);
        me.setEmail(cleanEmail);
        if (cleanDept != null) {
            me.setDepartment(cleanDept);
        }
        me.setTelegramChatId(cleanChatId);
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
        String cleanName = fullName != null ? fullName.trim() : "";
        String cleanEmail = email != null && !email.isBlank() ? email.trim() : null;
        String cleanDept = department != null && !department.isBlank() ? department.trim() : "ИТ-отдел";

        if (login.isBlank() || cleanName.isBlank()) {
            ra.addFlashAttribute("error", "Заполните логин и полное имя сотрудника.");
            return "redirect:/settings?tab=team";
        }
        if (!USERNAME_PATTERN.matcher(login).matches()) {
            ra.addFlashAttribute("error", "Логин должен содержать 3–64 символа: строчные латинские буквы, цифры, точка, дефис или подчёркивание.");
            return "redirect:/settings?tab=team";
        }
        if (cleanName.length() > 128
                || (cleanEmail != null && cleanEmail.length() > 128)
                || cleanDept.length() > 128) {
            ra.addFlashAttribute("error", "Превышена допустимая длина полей участника.");
            return "redirect:/settings?tab=team";
        }
        if (cleanEmail != null && !EMAIL_PATTERN.matcher(cleanEmail).matches()) {
            ra.addFlashAttribute("error", "Укажите корректный email.");
            return "redirect:/settings?tab=team";
        }
        if (userRepo.findByUsername(login).isPresent()) {
            ra.addFlashAttribute("error", "Пользователь с логином «" + login + "» уже существует.");
            return "redirect:/settings?tab=team";
        }
        UserAccount created = new UserAccount(
                login,
                passwordEncoder.encode("demo123"),
                cleanName,
                cleanDept,
                role,
                specialization,
                null
        );
        if (cleanEmail != null) {
            created.setEmail(cleanEmail);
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
