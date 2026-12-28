package site.govana.vyzedesk.web;

import jakarta.servlet.http.HttpServletRequest;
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
    public List<Asset> activeOutages(Authentication authentication, HttpServletRequest request) {
        if (isAnonymous(authentication) || isFragmentOrApi(request)) {
            return List.of();
        }
        return assetRepo.findByMonitoringEnabledTrueAndStatusOrderByInventoryCodeAsc(AssetStatus.DOWN);
    }

    @ModelAttribute("globalOpenTicketsCount")
    public long globalOpenTicketsCount(Authentication authentication, HttpServletRequest request) {
        if (isAnonymous(authentication) || isFragmentOrApi(request)) {
            return 0L;
        }
        return ticketRepo.countByStatusIn(OPEN_STATUSES);
    }

    @ModelAttribute("monitoredTotalCount")
    public long monitoredTotalCount(Authentication authentication, HttpServletRequest request) {
        if (isAnonymous(authentication) || isFragmentOrApi(request)) {
            return 0L;
        }
        return assetRepo.countByMonitoringEnabledTrue();
    }

    @ModelAttribute("monitoredUpCount")
    public long monitoredUpCount(Authentication authentication, HttpServletRequest request) {
        if (isAnonymous(authentication) || isFragmentOrApi(request)) {
            return 0L;
        }
        return assetRepo.countByMonitoringEnabledTrueAndStatus(AssetStatus.UP);
    }

    @ModelAttribute("teamUsers")
    public List<UserAccount> teamUsers(Authentication authentication, HttpServletRequest request) {
        if (isAnonymous(authentication) || isFragmentOrApi(request)) {
            return List.of();
        }
        UserAccount me = currentUser(authentication);
        if (me == null || me.getRole() == Role.EMPLOYEE) {
            return List.of();
        }
        return userRepo.findAll();
    }

    @ModelAttribute("recentNotifications")
    public List<TicketEvent> recentNotifications(Authentication authentication, HttpServletRequest request) {
        if (isAnonymous(authentication) || isFragmentOrApi(request)) {
            return List.of();
        }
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

    private boolean isAnonymous(Authentication authentication) {
        return authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName());
    }

    private boolean isFragmentOrApi(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String uri = request.getRequestURI();
        if (uri == null) {
            return false;
        }
        return uri.startsWith("/api/")
                || uri.equals("/health")
                || uri.equals("/kb/suggest")
                || (uri.startsWith("/tickets/") && (uri.endsWith("/chat") || uri.endsWith("/drawer")));
    }
}
