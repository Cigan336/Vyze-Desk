package site.govana.vyzedesk.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "ticket_attachments")
public class TicketAttachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chat_message_id")
    private ChatMessage chatMessage;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "uploader_id")
    private UserAccount uploader;

    @Column(nullable = false, length = 255)
    private String originalFilename;

    @Column(nullable = false, unique = true, length = 128)
    private String storedFilename;

    @Column(nullable = false, length = 128)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    protected TicketAttachment() {
    }

    public TicketAttachment(Ticket ticket, ChatMessage chatMessage, UserAccount uploader,
                            String originalFilename, String storedFilename, String contentType,
                            long sizeBytes, LocalDateTime createdAt) {
        this.ticket = ticket;
        this.chatMessage = chatMessage;
        this.uploader = uploader;
        this.originalFilename = originalFilename;
        this.storedFilename = storedFilename;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.createdAt = createdAt;
    }

    public boolean isImage() {
        return contentType != null && contentType.startsWith("image/");
    }

    public String getFormattedSize() {
        if (sizeBytes < 1024) {
            return sizeBytes + " Б";
        }
        if (sizeBytes < 1024 * 1024) {
            return (sizeBytes / 1024) + " КБ";
        }
        return String.format("%.1f МБ", sizeBytes / (1024.0 * 1024.0));
    }

    public Long getId() {
        return id;
    }

    public Ticket getTicket() {
        return ticket;
    }

    public ChatMessage getChatMessage() {
        return chatMessage;
    }

    public UserAccount getUploader() {
        return uploader;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getStoredFilename() {
        return storedFilename;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
