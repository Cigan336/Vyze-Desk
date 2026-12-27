package site.govana.vyzedesk.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "telegram_notifications")
public class TelegramNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "recipient_id")
    private UserAccount recipient;

    @Column(length = 64)
    private String chatId;

    @Column(nullable = false, length = 2000)
    private String messageText;

    @Column(nullable = false)
    private boolean deliveredExternally;

    @Column(length = 64)
    private String actionTaken;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected TelegramNotification() {
    }

    public TelegramNotification(Ticket ticket, UserAccount recipient, String chatId,
                                String messageText, boolean deliveredExternally, LocalDateTime createdAt) {
        this.ticket = ticket;
        this.recipient = recipient;
        this.chatId = chatId;
        this.messageText = messageText;
        this.deliveredExternally = deliveredExternally;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public UserAccount getRecipient() {
        return recipient;
    }

    public String getChatId() {
        return chatId;
    }

    public String getMessageText() {
        return messageText;
    }

    public boolean isDeliveredExternally() {
        return deliveredExternally;
    }

    public String getActionTaken() {
        return actionTaken;
    }

    public void setActionTaken(String actionTaken) {
        this.actionTaken = actionTaken;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
