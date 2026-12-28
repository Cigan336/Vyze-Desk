package site.govana.vyzedesk.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.ChatMessageRepository;
import site.govana.vyzedesk.repository.TicketEventRepository;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.web.ResourceNotFoundException;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class TicketWorkflowService {

    private static final int MAX_MINUTES_PER_ACTION = 10080; // 7 суток

    private final TicketRepository ticketRepo;
    private final TicketEventRepository eventRepo;
    private final ChatMessageRepository chatRepo;
    private final AutoDispatchService autoDispatchService;
    private final TelegramNotificationPublisher notificationPublisher;

    public TicketWorkflowService(TicketRepository ticketRepo,
                                 TicketEventRepository eventRepo,
                                 ChatMessageRepository chatRepo,
                                 AutoDispatchService autoDispatchService,
                                 TelegramNotificationPublisher notificationPublisher) {
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
        this.chatRepo = chatRepo;
        this.autoDispatchService = autoDispatchService;
        this.notificationPublisher = notificationPublisher;
    }

    @Transactional
    public Ticket takeInProgress(Long ticketId, UserAccount actor) {
        Ticket ticket = getTicket(ticketId);
        if (ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new IllegalStateException("Нельзя взять в работу уже завершённую заявку.");
        }
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        if (actor != null && actor.getRole().isEngineer()) {
            ticket.setAssignee(actor);
        }
        ticket = ticketRepo.save(ticket);
        eventRepo.save(new TicketEvent(ticket, actor, TicketEventType.ASSIGNED,
                (actor != null ? actor.getFullName() : "Инженер") + " взял(а) заявку в работу.",
                LocalDateTime.now()));
        return ticket;
    }

    @Transactional
    public Ticket addComment(Long ticketId, UserAccount actor, String text, Integer minutesSpent) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Текст комментария не может быть пустым.");
        }
        String trimmed = text.trim();
        if (trimmed.length() > 1000) {
            throw new IllegalArgumentException("Комментарий не должен превышать 1000 символов.");
        }
        int mins = validateMinutes(minutesSpent);
        Ticket ticket = getTicket(ticketId);
        if (ticket.getStatus() == TicketStatus.CLOSED) {
            throw new IllegalStateException("Нельзя комментировать закрытую заявку.");
        }
        ticket.addTimeSpentMinutes(mins);
        ticket = ticketRepo.save(ticket);
        String msg = mins > 0 ? trimmed + " (+" + mins + " мин)" : trimmed;
        eventRepo.save(new TicketEvent(ticket, actor, TicketEventType.COMMENT, msg, LocalDateTime.now()));
        return ticket;
    }

    @Transactional
    public Ticket escalateToL3(Long ticketId, UserAccount actor, String reason) {
        Ticket ticket = getTicket(ticketId);
        if (ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new IllegalStateException("Нельзя эскалировать завершённую заявку.");
        }
        String effectiveReason = (reason == null || reason.isBlank())
                ? "Требуется углублённая диагностика старшим инженером L3."
                : reason.trim();

        UserAccount l3Engineer = autoDispatchService.pickLeastLoadedEngineer(LineLevel.L3, Specialization.SERVERS);
        ticket.setLineLevel(LineLevel.L3);
        ticket.setStatus(TicketStatus.ESCALATED);
        if (l3Engineer != null) {
            ticket.setAssignee(l3Engineer);
        }
        ticket = ticketRepo.save(ticket);

        String message = "Эскалация на L3 (" + (l3Engineer != null ? l3Engineer.getFullName() : "очередь L3") + "). Причина: " + effectiveReason;
        eventRepo.save(new TicketEvent(ticket, actor, TicketEventType.ESCALATED, message, LocalDateTime.now()));

        StringBuilder tg = new StringBuilder();
        tg.append("Тема: ").append(ticket.getTitle()).append("\nПричина: ").append(effectiveReason);
        if (ticket.getAsset() != null) {
            tg.append("\nОборудование: ").append(ticket.getAsset().getHardwareSummary());
        }
        notificationPublisher.publishTicketEvent(ticket, l3Engineer, "Эскалация на L3", tg.toString());
        return ticket;
    }

    @Transactional
    public Ticket resolveTicket(Long ticketId, UserAccount actor, String resolutionNote, Integer minutesSpent) {
        int mins = validateMinutes(minutesSpent);
        Ticket ticket = getTicket(ticketId);
        if (ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new IllegalStateException("Заявка уже решена или закрыта.");
        }
        ticket.addTimeSpentMinutes(mins);
        ticket.setStatus(TicketStatus.RESOLVED);
        ticket.setResolvedAt(LocalDateTime.now());
        if (actor != null && actor.getRole().isEngineer() && ticket.getAssignee() == null) {
            ticket.setAssignee(actor);
        }
        ticket = ticketRepo.save(ticket);

        String note = (resolutionNote == null || resolutionNote.isBlank())
                ? "Проблема устранена."
                : resolutionNote.trim();
        String msg = mins > 0 ? note + " (трудозатраты: +" + mins + " мин)" : note;
        eventRepo.save(new TicketEvent(ticket, actor, TicketEventType.RESOLVED, msg, LocalDateTime.now()));
        return ticket;
    }

    @Transactional
    public Ticket submitCsat(Long ticketId, UserAccount requester, int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new IllegalArgumentException("Оценка CSAT должна быть от 1 до 5.");
        }
        Ticket ticket = getTicket(ticketId);
        if (ticket.getStatus() != TicketStatus.RESOLVED) {
            throw new IllegalStateException("Оценить можно только решённую заявку (статус RESOLVED).");
        }
        ticket.setCsatRating(rating);
        ticket.setCsatComment(comment != null ? comment.trim() : null);
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setClosedAt(LocalDateTime.now());
        ticket = ticketRepo.save(ticket);

        String msg = "Оценка CSAT: " + rating + "/5." + (comment != null && !comment.isBlank() ? " " + comment.trim() : "");
        eventRepo.save(new TicketEvent(ticket, requester, TicketEventType.CLOSED, msg, LocalDateTime.now()));
        return ticket;
    }

    @Transactional
    public Ticket markWaitingUser(Long ticketId, UserAccount actor, String question) {
        Ticket ticket = getTicket(ticketId);
        if (ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new IllegalStateException("Нельзя поставить на паузу завершённую заявку.");
        }
        LocalDateTime now = LocalDateTime.now();
        ticket.setStatus(TicketStatus.WAITING_USER);
        ticket.setSlaPausedAt(now);
        ticket = ticketRepo.save(ticket);

        String trimmed = (question != null) ? question.trim() : "";
        String eventMsg = trimmed.isEmpty()
                ? "Таймер SLA поставлен на паузу — ожидается ответ сотрудника."
                : "Таймер SLA поставлен на паузу. Вопрос сотруднику: " + trimmed;
        eventRepo.save(new TicketEvent(ticket, actor, TicketEventType.WAITING_USER, eventMsg, now));

        if (!trimmed.isEmpty() && actor != null) {
            chatRepo.save(new ChatMessage(ticket, actor, trimmed, now));
        }
        return ticket;
    }

    @Transactional
    public Ticket resumeFromWaitingUser(Ticket ticket, UserAccount actor) {
        if (ticket.getStatus() != TicketStatus.WAITING_USER) {
            return ticket;
        }
        LocalDateTime now = LocalDateTime.now();
        int pausedMinutes = 0;
        if (ticket.getSlaPausedAt() != null) {
            pausedMinutes = (int) Math.max(0, Duration.between(ticket.getSlaPausedAt(), now).toMinutes());
            ticket.setSlaDeadline(ticket.getSlaDeadline().plusMinutes(pausedMinutes));
            ticket.addPausedMinutes(pausedMinutes);
            ticket.setSlaPausedAt(null);
        }
        ticket.setStatus(TicketStatus.IN_PROGRESS);
        ticket = ticketRepo.save(ticket);
        eventRepo.save(new TicketEvent(ticket, actor, TicketEventType.ASSIGNED,
                "Сотрудник ответил в чате — работа возобновлена, SLA продлён на " + pausedMinutes + " мин.", now));
        return ticket;
    }

    public Ticket getTicket(Long ticketId) {
        return ticketRepo.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Заявка с ID " + ticketId + " не найдена."));
    }

    private int validateMinutes(Integer minutesSpent) {
        if (minutesSpent == null) {
            return 0;
        }
        if (minutesSpent < 0 || minutesSpent > MAX_MINUTES_PER_ACTION) {
            throw new IllegalArgumentException("Трудозатраты должны быть от 0 до " + MAX_MINUTES_PER_ACTION + " минут.");
        }
        return minutesSpent;
    }
}
