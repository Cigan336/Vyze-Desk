package site.govana.vyzedesk.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.TelegramNotificationRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class TelegramBotServiceTest {

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private TelegramBotService telegramBotService;

    @Autowired
    private TelegramNotificationRepository telegramRepo;

    @Autowired
    private UserAccountRepository userRepo;

    @Test
    void publishesNotificationAndHandlesTakeEscalateResolveCallbacks() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();

        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Нет звука в наушниках", "Не работает аудиоустройство.", TicketCategory.HARDWARE, null);

        List<TelegramNotification> all = telegramRepo.findAllByOrderByCreatedAtDesc();
        TelegramNotification notif = all.stream()
                .filter(n -> n.getTicket().getId().equals(ticket.getId()))
                .findFirst()
                .orElseThrow();

        assertThat(notif.getMessageText()).contains(ticket.getTicketNumber());

        Ticket taken = telegramBotService.handleCallback(notif.getId(), "take", petrov);
        assertThat(taken.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(telegramRepo.findById(notif.getId()).orElseThrow().getActionTaken()).contains("Взято в работу");

        Ticket escalated = telegramBotService.handleCallback(notif.getId(), "escalate", petrov);
        assertThat(escalated.getStatus()).isEqualTo(TicketStatus.ESCALATED);
        assertThat(escalated.getLineLevel()).isEqualTo(LineLevel.L3);

        Ticket resolved = telegramBotService.handleCallback(notif.getId(), "resolve", escalated.getAssignee());
        assertThat(resolved.getStatus()).isEqualTo(TicketStatus.RESOLVED);
    }
}
