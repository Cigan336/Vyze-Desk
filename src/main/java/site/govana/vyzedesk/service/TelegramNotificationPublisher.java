package site.govana.vyzedesk.service;

import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.UserAccount;

public interface TelegramNotificationPublisher {
    void publishTicketEvent(Ticket ticket, UserAccount recipient, String heading, String details);
}
