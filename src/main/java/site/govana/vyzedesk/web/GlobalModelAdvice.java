package site.govana.vyzedesk.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.UserAccountRepository;

@ControllerAdvice
public class GlobalModelAdvice {

    private final UserAccountRepository userRepo;

    public GlobalModelAdvice(UserAccountRepository userRepo) {
        this.userRepo = userRepo;
    }

    @ModelAttribute("currentUser")
    public UserAccount currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return null;
        }
        return userRepo.findByUsername(authentication.getName()).orElse(null);
    }
}
