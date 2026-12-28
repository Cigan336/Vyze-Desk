package site.govana.vyzedesk.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.*;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class AutoDispatchService {

    public static final Set<TicketStatus> OPEN_STATUSES = Set.of(
            TicketStatus.NEW, TicketStatus.IN_PROGRESS, TicketStatus.WAITING_USER, TicketStatus.ESCALATED
    );

    private final AtomicLong ticketSequence = new AtomicLong(0);

    private final TicketRepository ticketRepo;
    private final TicketEventRepository eventRepo;
    private final AssetRepository assetRepo;
    private final RoutingRuleRepository ruleRepo;
    private final UserAccountRepository userRepo;
    private final TelegramNotificationPublisher notificationPublisher;

    public AutoDispatchService(TicketRepository ticketRepo,
                               TicketEventRepository eventRepo,
                               AssetRepository assetRepo,
                               RoutingRuleRepository ruleRepo,
                               UserAccountRepository userRepo,
                               TelegramNotificationPublisher notificationPublisher) {
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
        this.assetRepo = assetRepo;
        this.ruleRepo = ruleRepo;
        this.userRepo = userRepo;
        this.notificationPublisher = notificationPublisher;
    }

    @Transactional
    public Ticket createUserTicket(UserAccount requester, String title, String description,
                                   TicketCategory category, Long explicitAssetId) {
        LocalDateTime now = LocalDateTime.now();

        Asset asset = resolveAsset(requester, explicitAssetId);
        RoutingRule rule = ruleRepo.findByCategory(category)
                .orElseGet(() -> new RoutingRule(category, LineLevel.L2, Specialization.WORKSTATIONS, 4, TicketPriority.MEDIUM));

        UserAccount assignee = pickLeastLoadedEngineer(rule.getTargetLine(), rule.getTargetSpecialization());
        String ticketNumber = generateNextNumber();
        LocalDateTime slaDeadline = now.plusHours(rule.getSlaHours());

        Ticket ticket = new Ticket(
                ticketNumber, title, description, category,
                rule.getDefaultPriority(), TicketStatus.NEW, rule.getTargetLine(),
                TicketSource.USER, requester, assignee, asset, slaDeadline, now
        );
        ticket = ticketRepo.save(ticket);

        eventRepo.save(new TicketEvent(ticket, requester, TicketEventType.CREATED,
                "Заявка создана пользователем " + requester.getFullName() + ".", now));

        String assetInfo = asset != null
                ? "Автоматически прикреплён актив CMDB: " + asset.getHardwareSummary() + "."
                : "Закреплённый актив в CMDB не найден.";
        String assigneeInfo = assignee != null
                ? "Назначен " + assignee.getFullName() + " (" + rule.getTargetLine().name() + ", SLA " + rule.getSlaHours() + " ч)."
                : "Свободный инженер не найден — заявка в очереди " + rule.getTargetLine().name() + ".";
        eventRepo.save(new TicketEvent(ticket, null, TicketEventType.AUTO_DISPATCHED,
                assetInfo + " " + assigneeInfo, now.plusSeconds(1)));

        StringBuilder tgDetails = new StringBuilder();
        tgDetails.append("Тема: ").append(title)
                .append("\nКатегория: ").append(category.getDisplayName())
                .append(" · Приоритет: ").append(rule.getDefaultPriority().getDisplayName())
                .append("\nАвтор: ").append(requester.getFullName()).append(" (").append(requester.getDepartment()).append(")");
        if (asset != null) {
            tgDetails.append("\nОборудование: ").append(asset.getHardwareSummary());
        }
        notificationPublisher.publishTicketEvent(
                ticket, assignee,
                "Новая заявка (" + rule.getTargetLine().name() + ")",
                tgDetails.toString()
        );

        return ticket;
    }

    @Transactional
    public Ticket createProactiveIncident(Asset asset, String reason) {
        LocalDateTime now = LocalDateTime.now();
        UserAccount assignee = pickLeastLoadedEngineer(LineLevel.L3, Specialization.SERVERS);
        String ticketNumber = generateNextNumber();
        String title = "Недоступен узел " + asset.getInventoryCode() + " (" + asset.getName() + ")";
        String description = "Автоматически созданный проактивный инцидент.\n" + reason + "\nКонтекст CMDB: " + asset.getHardwareSummary();

        Ticket ticket = new Ticket(
                ticketNumber, title, description, TicketCategory.SERVER_INCIDENT,
                TicketPriority.CRITICAL, TicketStatus.NEW, LineLevel.L3,
                TicketSource.PROACTIVE_MONITORING, null, assignee, asset, now.plusHours(1), now
        );
        ticket = ticketRepo.save(ticket);

        eventRepo.save(new TicketEvent(ticket, null, TicketEventType.PROACTIVE_ALERT,
                "Мониторинг зафиксировал сбой узла " + asset.getHardwareSummary() + ". "
                        + (assignee != null ? "Назначен " + assignee.getFullName() + " (L3)." : "Направлено на линию L3."),
                now));

        notificationPublisher.publishTicketEvent(
                ticket, assignee,
                "ПРОАКТИВНЫЙ АЛЕРТ (L3 · Критический)",
                "Узел: " + asset.getHardwareSummary() + "\n" + reason
        );
        return ticket;
    }

    public UserAccount pickLeastLoadedEngineer(LineLevel line, Specialization specialization) {
        Role targetRole = (line == LineLevel.L3) ? Role.ENGINEER_L3 : Role.ENGINEER_L2;
        List<UserAccount> candidates = userRepo.findByRoleAndSpecialization(targetRole, specialization);
        if (candidates.isEmpty()) {
            candidates = userRepo.findByRole(targetRole);
        }
        if (candidates.isEmpty()) {
            candidates = userRepo.findByRole(Role.ENGINEER_L3);
        }
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.stream()
                .min(Comparator
                        .comparingLong((UserAccount u) -> ticketRepo.countByAssigneeAndStatusIn(u, OPEN_STATUSES))
                        .thenComparing(UserAccount::getId))
                .orElse(null);
    }

    private Asset resolveAsset(UserAccount requester, Long explicitAssetId) {
        if (explicitAssetId != null) {
            return assetRepo.findById(explicitAssetId).orElse(null);
        }
        List<Asset> owned = assetRepo.findByOwnerOrderByAssetTypeAsc(requester);
        return owned.isEmpty() ? null : owned.getFirst();
    }

    public synchronized String generateNextNumber() {
        long dbMax = ticketRepo.findAllTicketNumbers().stream()
                .filter(n -> n != null && n.startsWith("VYZE-"))
                .mapToLong(n -> {
                    try {
                        return Long.parseLong(n.substring(5));
                    } catch (NumberFormatException e) {
                        return 0L;
                    }
                })
                .max()
                .orElse(0L);
        long next = Math.max(ticketSequence.get(), dbMax) + 1;
        ticketSequence.set(next);
        return String.format("VYZE-%04d", next);
    }
}
