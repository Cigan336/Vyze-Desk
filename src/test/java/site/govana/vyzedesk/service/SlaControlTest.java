package site.govana.vyzedesk.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class SlaControlTest {

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private TicketWorkflowService workflowService;

    @Autowired
    private TicketChatService chatService;

    @Autowired
    private SlaMonitorService slaMonitorService;

    @Autowired
    private TicketRepository ticketRepo;

    @Autowired
    private UserAccountRepository userRepo;

    @Test
    void waitingUserPausesSlaAndEmployeeReplyResumesAndExtendsDeadline() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();

        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Нужна настройка Outlook", "Не приходят письма", TicketCategory.SOFTWARE, null);
        workflowService.takeInProgress(ticket.getId(), petrov);

        LocalDateTime originalDeadline = ticket.getSlaDeadline();
        ticket = workflowService.markWaitingUser(ticket.getId(), petrov, "Подскажите код ошибки?");
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.WAITING_USER);
        assertThat(ticket.isSlaPaused()).isTrue();

        // Имитируем паузу 30 минут
        ticket.setSlaPausedAt(LocalDateTime.now().minusMinutes(30));
        ticketRepo.save(ticket);

        chatService.sendMessage(ticket.getId(), ivanov, "Ошибка 0x8004011D");
        Ticket resumed = ticketRepo.findById(ticket.getId()).orElseThrow();
        assertThat(resumed.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(resumed.getSlaPausedAt()).isNull();
        assertThat(resumed.getTotalPausedMinutes()).isGreaterThanOrEqualTo(29);
        assertThat(resumed.getSlaDeadline()).isAfter(originalDeadline.plusMinutes(25));
    }

    @Test
    void slaMonitorNotifiesManagerOnceOnBreach() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Срочный сбой", "Нужно срочно", TicketCategory.HARDWARE, null);
        ticket.setSlaDeadline(LocalDateTime.now().minusMinutes(10));
        ticketRepo.save(ticket);

        slaMonitorService.checkSlaDeadlines();
        Ticket checked = ticketRepo.findById(ticket.getId()).orElseThrow();
        assertThat(checked.isSlaBreachNotified()).isTrue();

        // Повторная проверка не должна падать или сбрасывать флаг
        slaMonitorService.checkSlaDeadlines();
        assertThat(ticketRepo.findById(ticket.getId()).orElseThrow().isSlaBreachNotified()).isTrue();
    }
}
