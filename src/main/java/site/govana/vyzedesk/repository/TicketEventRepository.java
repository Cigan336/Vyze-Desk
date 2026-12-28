package site.govana.vyzedesk.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketEvent;

import java.util.List;

public interface TicketEventRepository extends JpaRepository<TicketEvent, Long> {
    List<TicketEvent> findByTicketOrderByCreatedAtAsc(Ticket ticket);

    @Query("select e from TicketEvent e join fetch e.ticket t left join fetch t.requester left join fetch e.author order by e.createdAt desc")
    List<TicketEvent> findRecentWithDetails(Pageable pageable);
}
