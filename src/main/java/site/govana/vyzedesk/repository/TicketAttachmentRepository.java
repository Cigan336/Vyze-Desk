package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.ChatMessage;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketAttachment;

import java.util.List;

public interface TicketAttachmentRepository extends JpaRepository<TicketAttachment, Long> {
    List<TicketAttachment> findByTicketOrderByCreatedAtAsc(Ticket ticket);
    List<TicketAttachment> findByChatMessage(ChatMessage chatMessage);
}
