package site.govana.vyzedesk.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.AssetStatus;
import site.govana.vyzedesk.domain.TicketStatus;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.util.List;

@ControllerAdvice
public class GlobalModelAdvice {

    private static final List<TicketStatus> OPEN_STATUSES = List.of(
            TicketStatus.NEW, TicketStatus.IN_PROGRESS, TicketStatus.WAITING_USER, TicketStatus.ESCALATED
    );

    private final UserAccountRepository userRepo;
    private final AssetRepository assetRepo;
    private final TicketRepository ticketRepo;

    public GlobalModelAdvice(UserAccountRepository userRepo, AssetRepository assetRepo, TicketRepository ticketRepo) {
        this.userRepo = userRepo;
        this.assetRepo = assetRepo;
        this.ticketRepo = ticketRepo;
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

    @ModelAttribute("globalOpenTicketsCount")
    public long globalOpenTicketsCount() {
        return ticketRepo.countByStatusIn(OPEN_STATUSES);
    }

    @ModelAttribute("monitoredTotalCount")
    public int monitoredTotalCount() {
        return assetRepo.findByMonitoringEnabledTrue().size();
    }

    @ModelAttribute("monitoredUpCount")
    public long monitoredUpCount() {
        return assetRepo.findByMonitoringEnabledTrue().stream()
                .filter(a -> a.getStatus() == AssetStatus.UP)
                .count();
    }
}
