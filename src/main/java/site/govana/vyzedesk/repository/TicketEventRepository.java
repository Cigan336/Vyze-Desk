package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketEvent;

import java.util.List;

public interface TicketEventRepository extends JpaRepository<TicketEvent, Long> {
    List<TicketEvent> findByTicketOrderByCreatedAtAsc(Ticket ticket);
}
