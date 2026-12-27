package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.RoutingRule;
import site.govana.vyzedesk.domain.TicketCategory;

import java.util.Optional;

public interface RoutingRuleRepository extends JpaRepository<RoutingRule, Long> {
    Optional<RoutingRule> findByCategory(TicketCategory category);
}
