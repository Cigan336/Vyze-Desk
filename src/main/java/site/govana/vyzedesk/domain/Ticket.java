package site.govana.vyzedesk.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "tickets")
public class Ticket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String ticketNumber;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TicketCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TicketPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private TicketStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 8)
    private LineLevel lineLevel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private TicketSource source;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "requester_id")
    private UserAccount requester;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "assignee_id")
    private UserAccount assignee;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "asset_id")
    private Asset asset;

    @Column(nullable = false)
    private LocalDateTime slaDeadline;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime resolvedAt;

    private LocalDateTime closedAt;

    @Column(nullable = false)
    private int timeSpentMinutes = 0;

    private Integer csatRating;

    @Column(length = 500)
    private String csatComment;

    protected Ticket() {
    }

    public Ticket(String ticketNumber, String title, String description, TicketCategory category,
                  TicketPriority priority, TicketStatus status, LineLevel lineLevel, TicketSource source,
                  UserAccount requester, UserAccount assignee, Asset asset,
                  LocalDateTime slaDeadline, LocalDateTime createdAt) {
        this.ticketNumber = ticketNumber;
        this.title = title;
        this.description = description;
        this.category = category;
        this.priority = priority;
        this.status = status;
        this.lineLevel = lineLevel;
        this.source = source;
        this.requester = requester;
        this.assignee = assignee;
        this.asset = asset;
        this.slaDeadline = slaDeadline;
        this.createdAt = createdAt;
    }

    public boolean isSlaBreached() {
        LocalDateTime reference = resolvedAt != null ? resolvedAt : LocalDateTime.now();
        return reference.isAfter(slaDeadline);
    }

    public Long getId() {
        return id;
    }

    public String getTicketNumber() {
        return ticketNumber;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TicketCategory getCategory() {
        return category;
    }

    public TicketPriority getPriority() {
        return priority;
    }

    public void setPriority(TicketPriority priority) {
        this.priority = priority;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public void setStatus(TicketStatus status) {
        this.status = status;
    }

    public LineLevel getLineLevel() {
        return lineLevel;
    }

    public void setLineLevel(LineLevel lineLevel) {
        this.lineLevel = lineLevel;
    }

    public TicketSource getSource() {
        return source;
    }

    public UserAccount getRequester() {
        return requester;
    }

    public UserAccount getAssignee() {
        return assignee;
    }

    public void setAssignee(UserAccount assignee) {
        this.assignee = assignee;
    }

    public Asset getAsset() {
        return asset;
    }

    public void setAsset(Asset asset) {
        this.asset = asset;
    }

    public LocalDateTime getSlaDeadline() {
        return slaDeadline;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public int getTimeSpentMinutes() {
        return timeSpentMinutes;
    }

    public void setTimeSpentMinutes(int timeSpentMinutes) {
        this.timeSpentMinutes = timeSpentMinutes;
    }

    public void addTimeSpentMinutes(int minutes) {
        if (minutes > 0) {
            this.timeSpentMinutes += minutes;
        }
    }

    public Integer getCsatRating() {
        return csatRating;
    }

    public void setCsatRating(Integer csatRating) {
        this.csatRating = csatRating;
    }

    public String getCsatComment() {
        return csatComment;
    }

    public void setCsatComment(String csatComment) {
        this.csatComment = csatComment;
    }
}
