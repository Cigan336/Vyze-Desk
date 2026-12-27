package site.govana.vyzedesk.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;
import site.govana.vyzedesk.domain.TelegramNotification;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.TelegramNotificationRepository;

import java.time.LocalDateTime;

@Component
@ConditionalOnMissingBean(name = "telegramBotService")
public class DatabaseOnlyNotificationPublisher implements TelegramNotificationPublisher {

    private final TelegramNotificationRepository telegramRepo;

    public DatabaseOnlyNotificationPublisher(TelegramNotificationRepository telegramRepo) {
        this.telegramRepo = telegramRepo;
    }

    @Override
    public void publishTicketEvent(Ticket ticket, UserAccount recipient, String heading, String details) {
        String text = "[" + ticket.getTicketNumber() + "] " + heading + "\n" + details;
        String chatId = recipient != null ? recipient.getTelegramChatId() : null;
        telegramRepo.save(new TelegramNotification(ticket, recipient, chatId, text, false, LocalDateTime.now()));
    }
}
