package site.govana.vyzedesk.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.TicketEventRepository;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class SlaMonitorService {

    private final TicketRepository ticketRepo;
    private final TicketEventRepository eventRepo;
    private final UserAccountRepository userRepo;
    private final TelegramNotificationPublisher notificationPublisher;

    public SlaMonitorService(TicketRepository ticketRepo,
                             TicketEventRepository eventRepo,
                             UserAccountRepository userRepo,
                             TelegramNotificationPublisher notificationPublisher) {
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
        this.userRepo = userRepo;
        this.notificationPublisher = notificationPublisher;
    }

    @Scheduled(fixedDelayString = "${vyze.monitoring.interval-ms:30000}", initialDelay = 20000)
    @Transactional
    public void checkSlaDeadlines() {
        List<Ticket> tickets = ticketRepo.findAll();
        UserAccount manager = userRepo.findByRole(Role.MANAGER).stream().findFirst().orElse(null);

        for (Ticket ticket : tickets) {
            if (!ticket.getStatus().isOpen() || ticket.isSlaPaused()) {
                continue;
            }
            if (ticket.isSlaBreached() && !ticket.isSlaBreachNotified()) {
                ticket.setSlaBreachNotified(true);
                ticketRepo.save(ticket);
                eventRepo.save(new TicketEvent(ticket, null, TicketEventType.SLA_ALERT,
                        "Нарушен дедлайн SLA. Уведомление направлено руководителю ИТ.", LocalDateTime.now()));
                notificationPublisher.publishTicketEvent(
                        ticket,
                        manager != null ? manager : ticket.getAssignee(),
                        "НАРУШЕНИЕ SLA",
                        "Заявка «" + ticket.getTitle() + "» превысила срок SLA."
                );
            } else if (ticket.isSlaAtRisk() && !ticket.isSlaWarningSent()) {
                ticket.setSlaWarningSent(true);
                ticketRepo.save(ticket);
                eventRepo.save(new TicketEvent(ticket, null, TicketEventType.SLA_ALERT,
                        "Риск нарушения SLA: осталось менее 25% времени до дедлайна.", LocalDateTime.now()));
                notificationPublisher.publishTicketEvent(
                        ticket,
                        ticket.getAssignee(),
                        "РИСК SLA (<25% времени)",
                        "Успейте решить заявку «" + ticket.getTitle() + "» до дедлайна."
                );
            }
        }
    }
}
