package site.govana.vyzedesk.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.KnowledgeArticleRepository;
import site.govana.vyzedesk.repository.TicketEventRepository;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.web.ResourceNotFoundException;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class KnowledgeBaseService {

    private final KnowledgeArticleRepository articleRepo;
    private final TicketRepository ticketRepo;
    private final TicketEventRepository eventRepo;

    public KnowledgeBaseService(KnowledgeArticleRepository articleRepo,
                                TicketRepository ticketRepo,
                                TicketEventRepository eventRepo) {
        this.articleRepo = articleRepo;
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
    }

    @Transactional(readOnly = true)
    public List<KnowledgeArticle> listAll(String query, TicketCategory category) {
        List<KnowledgeArticle> base = (category != null)
                ? articleRepo.findByCategoryOrderByHelpfulCountDesc(category)
                : articleRepo.findAllByOrderByHelpfulCountDescCreatedAtDesc();
        if (query == null || query.isBlank()) {
            return base;
        }
        String needle = query.trim().toLowerCase(Locale.ROOT);
        return base.stream()
                .filter(a -> matchesText(a, needle))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<KnowledgeArticle> suggestForTicket(String query, TicketCategory category) {
        String cleanQuery = query != null ? query.trim().toLowerCase(Locale.ROOT) : "";
        if (cleanQuery.length() < 2 && category == null) {
            return List.of();
        }
        String[] tokens = cleanQuery.isEmpty()
                ? new String[0]
                : Arrays.stream(cleanQuery.split("[\\s,;:.!?/()-]+"))
                .filter(w -> w.length() >= 2)
                .toArray(String[]::new);

        return articleRepo.findAllByOrderByHelpfulCountDescCreatedAtDesc().stream()
                .map(article -> Map.entry(article, score(article, tokens, category)))
                .filter(entry -> tokens.length > 0 ? entry.getValue() > 0 : entry.getKey().getCategory() == category)
                .sorted(Comparator.<Map.Entry<KnowledgeArticle, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(e -> -e.getKey().getHelpfulCount()))
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();
    }

    @Transactional(readOnly = true)
    public KnowledgeArticle getById(Long id) {
        return articleRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Статья с ID " + id + " не найдена."));
    }

    @Transactional
    public KnowledgeArticle createArticle(String title, TicketCategory category, String content,
                                          String keywords, UserAccount author) {
        if (title == null || title.isBlank() || content == null || content.isBlank()) {
            throw new IllegalArgumentException("Укажите заголовок и текст статьи.");
        }
        return articleRepo.save(new KnowledgeArticle(
                title.trim(),
                category != null ? category : TicketCategory.SOFTWARE,
                content.trim(),
                keywords != null ? keywords.trim() : "",
                author,
                0,
                LocalDateTime.now()
        ));
    }

    @Transactional
    public KnowledgeArticle createFromTicket(Long ticketId, UserAccount author) {
        Ticket ticket = ticketRepo.findById(ticketId)
                .orElseThrow(() -> new IllegalArgumentException("Заявка с ID " + ticketId + " не найдена."));
        if (ticket.getStatus() != TicketStatus.RESOLVED && ticket.getStatus() != TicketStatus.CLOSED) {
            throw new IllegalStateException("Опубликовать в Базу знаний можно только решённую или закрытую заявку.");
        }
        String resolution = eventRepo.findByTicketOrderByCreatedAtAsc(ticket).stream()
                .filter(e -> e.getEventType() == TicketEventType.RESOLVED)
                .map(TicketEvent::getMessage)
                .reduce((first, second) -> second)
                .orElse("Проблема устранена специалистом поддержки.");

        String body = "Симптом:\n" + ticket.getDescription() + "\n\nРешение (по заявке " + ticket.getTicketNumber() + "):\n" + resolution;
        String keywords = ticket.getTitle() + " " + ticket.getCategory().getDisplayName();
        return articleRepo.save(new KnowledgeArticle(
                ticket.getTitle(),
                ticket.getCategory(),
                body,
                keywords,
                author,
                0,
                LocalDateTime.now()
        ));
    }

    @Transactional
    public KnowledgeArticle markHelpful(Long id) {
        KnowledgeArticle article = getById(id);
        article.incrementHelpful();
        return articleRepo.save(article);
    }

    private boolean matchesText(KnowledgeArticle article, String needle) {
        return contains(article.getTitle(), needle)
                || contains(article.getKeywords(), needle)
                || contains(article.getContent(), needle);
    }

    private int score(KnowledgeArticle article, String[] tokens, TicketCategory category) {
        int score = 0;
        if (category != null && article.getCategory() == category && tokens.length == 0) {
            score += 1;
        }
        boolean tokenMatched = false;
        for (String token : tokens) {
            if (contains(article.getTitle(), token)) {
                score += 5;
                tokenMatched = true;
            }
            if (contains(article.getKeywords(), token)) {
                score += 4;
                tokenMatched = true;
            }
            if (contains(article.getContent(), token)) {
                score += 2;
                tokenMatched = true;
            }
        }
        if (tokenMatched && category != null && article.getCategory() == category) {
            score += 2;
        }
        return score;
    }

    private boolean contains(String haystack, String needle) {
        return haystack != null && haystack.toLowerCase(Locale.ROOT).contains(needle);
    }
}
