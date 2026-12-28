package site.govana.vyzedesk.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "knowledge_articles")
public class KnowledgeArticle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TicketCategory category;

    @Column(nullable = false, length = 4000)
    private String content;

    @Column(length = 500)
    private String keywords;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "author_id")
    private UserAccount author;

    @Column(nullable = false)
    private int helpfulCount = 0;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected KnowledgeArticle() {
    }

    public KnowledgeArticle(String title, TicketCategory category, String content,
                            String keywords, UserAccount author, int helpfulCount,
                            LocalDateTime createdAt) {
        this.title = title;
        this.category = category;
        this.content = content;
        this.keywords = keywords;
        this.author = author;
        this.helpfulCount = helpfulCount;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public TicketCategory getCategory() {
        return category;
    }

    public String getContent() {
        return content;
    }

    public String getKeywords() {
        return keywords;
    }

    public UserAccount getAuthor() {
        return author;
    }

    public int getHelpfulCount() {
        return helpfulCount;
    }

    public void incrementHelpful() {
        this.helpfulCount++;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
