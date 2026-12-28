package site.govana.vyzedesk.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.AssetStatus;
import site.govana.vyzedesk.domain.Role;
import site.govana.vyzedesk.domain.TicketEvent;
import site.govana.vyzedesk.domain.TicketStatus;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.repository.TicketEventRepository;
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
    private final TicketEventRepository eventRepo;

    public GlobalModelAdvice(UserAccountRepository userRepo,
                             AssetRepository assetRepo,
                             TicketRepository ticketRepo,
                             TicketEventRepository eventRepo) {
        this.userRepo = userRepo;
        this.assetRepo = assetRepo;
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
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

    @ModelAttribute("teamUsers")
    public List<UserAccount> teamUsers() {
        return userRepo.findAll();
    }

    @ModelAttribute("recentNotifications")
    public List<TicketEvent> recentNotifications(Authentication authentication) {
        UserAccount me = currentUser(authentication);
        if (me == null) {
            return List.of();
        }
        List<TicketEvent> events = eventRepo.findRecentWithDetails(PageRequest.of(0, 12));
        if (me.getRole() == Role.EMPLOYEE) {
            return events.stream()
                    .filter(ev -> ev.getTicket() != null
                            && ev.getTicket().getRequester() != null
                            && ev.getTicket().getRequester().getId().equals(me.getId()))
                    .limit(6)
                    .toList();
        }
        return events.stream().limit(6).toList();
    }
}
