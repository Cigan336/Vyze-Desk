package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.KnowledgeArticle;
import site.govana.vyzedesk.domain.TicketCategory;

import java.util.List;

public interface KnowledgeArticleRepository extends JpaRepository<KnowledgeArticle, Long> {
    List<KnowledgeArticle> findAllByOrderByHelpfulCountDescCreatedAtDesc();
    List<KnowledgeArticle> findByCategoryOrderByHelpfulCountDesc(TicketCategory category);
}
