package site.govana.vyzedesk.service;

import org.springframework.context.annotation.Lazy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.ChatMessage;
import site.govana.vyzedesk.domain.Role;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketStatus;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.ChatMessageRepository;
import site.govana.vyzedesk.repository.TicketRepository;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TicketChatService {

    private final ChatMessageRepository chatRepo;
    private final TicketRepository ticketRepo;
    private final TicketWorkflowService workflowService;

    public TicketChatService(ChatMessageRepository chatRepo,
                             TicketRepository ticketRepo,
                             @Lazy TicketWorkflowService workflowService) {
        this.chatRepo = chatRepo;
        this.ticketRepo = ticketRepo;
        this.workflowService = workflowService;
    }

    public boolean canViewChat(Ticket ticket, UserAccount user) {
        if (user == null || ticket == null) {
            return false;
        }
        if (user.getRole() == Role.MANAGER || user.getRole().isEngineer()) {
            return true;
        }
        if (ticket.getRequester() != null && ticket.getRequester().getId().equals(user.getId())) {
            return true;
        }
        return ticket.getAssignee() != null && ticket.getAssignee().getId().equals(user.getId());
    }

    public boolean canSendMessage(Ticket ticket, UserAccount user) {
        if (user == null || ticket == null) {
            return false;
        }
        TicketStatus status = ticket.getStatus();
        if (status != TicketStatus.IN_PROGRESS && status != TicketStatus.WAITING_USER && status != TicketStatus.ESCALATED) {
            return false;
        }
        if (user.getRole() == Role.MANAGER) {
            return true;
        }
        boolean isRequester = ticket.getRequester() != null && ticket.getRequester().getId().equals(user.getId());
        boolean isAssignee = ticket.getAssignee() != null && ticket.getAssignee().getId().equals(user.getId());
        return isRequester || isAssignee;
    }

    @Transactional(readOnly = true)
    public List<ChatMessage> getMessages(Long ticketId, UserAccount viewer) {
        Ticket ticket = findTicket(ticketId);
        if (!canViewChat(ticket, viewer)) {
            throw new AccessDeniedException("Нет доступа к чату этой заявки.");
        }
        return chatRepo.findByTicketOrderByCreatedAtAsc(ticket);
    }

    @Transactional
    public ChatMessage sendMessage(Long ticketId, UserAccount sender, String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Сообщение не может быть пустым.");
        }
        String trimmed = content.trim();
        if (trimmed.length() > 2000) {
            throw new IllegalArgumentException("Сообщение не должно превышать 2000 символов.");
        }
        Ticket ticket = findTicket(ticketId);
        if (ticket.getStatus() == TicketStatus.NEW) {
            throw new IllegalStateException("Чат откроется, как только специалист примет заявку в работу.");
        }
        if (ticket.getStatus() == TicketStatus.RESOLVED || ticket.getStatus() == TicketStatus.CLOSED) {
            throw new IllegalStateException("Заявка завершена — отправка сообщений закрыта.");
        }
        if (!canSendMessage(ticket, sender)) {
            throw new AccessDeniedException("Отправлять сообщения могут только автор заявки и назначенный специалист.");
        }
        ChatMessage saved = chatRepo.save(new ChatMessage(ticket, sender, trimmed, LocalDateTime.now()));
        if (ticket.getStatus() == TicketStatus.WAITING_USER
                && ticket.getRequester() != null
                && sender != null
                && ticket.getRequester().getId().equals(sender.getId())) {
            workflowService.resumeFromWaitingUser(ticket, sender);
        }
        return saved;
    }

    private Ticket findTicket(Long ticketId) {
        return ticketRepo.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Заявка с ID " + ticketId + " не найдена."));
    }
}
