package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.ChatMessage;
import site.govana.vyzedesk.domain.Ticket;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findByTicketOrderByCreatedAtAsc(Ticket ticket);
}
