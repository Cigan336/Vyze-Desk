package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketStatus;
import site.govana.vyzedesk.domain.UserAccount;

import java.util.Collection;
import java.util.List;

public interface TicketRepository extends JpaRepository<Ticket, Long> {
    long countByStatusIn(Collection<TicketStatus> statuses);
    long countByAssigneeAndStatusIn(UserAccount assignee, Collection<TicketStatus> statuses);
    boolean existsByAssetAndStatusIn(Asset asset, Collection<TicketStatus> statuses);
    List<Ticket> findAllByOrderByCreatedAtDesc();
    List<Ticket> findByRequesterOrderByCreatedAtDesc(UserAccount requester);
    List<Ticket> findByAssigneeOrderByCreatedAtDesc(UserAccount assignee);
    List<Ticket> findByAssetOrderByCreatedAtDesc(Asset asset);

    @Query("select t.ticketNumber from Ticket t")
    List<String> findAllTicketNumbers();
}
