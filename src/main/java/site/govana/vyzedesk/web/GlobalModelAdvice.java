package site.govana.vyzedesk.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.AssetStatus;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.util.List;

@ControllerAdvice
public class GlobalModelAdvice {

    private final UserAccountRepository userRepo;
    private final AssetRepository assetRepo;

    public GlobalModelAdvice(UserAccountRepository userRepo, AssetRepository assetRepo) {
        this.userRepo = userRepo;
        this.assetRepo = assetRepo;
    }

    @ModelAttribute("currentUser")
    public UserAccount currentUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            return null;
        }
        return userRepo.findByUsername(authentication.getName()).orElse(null);
    }

    @ModelAttribute("activeOutages")
    public List<Asset> activeOutages() {
        return assetRepo.findByMonitoringEnabledTrueAndStatusOrderByInventoryCodeAsc(AssetStatus.DOWN);
    }
}
