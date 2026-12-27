package site.govana.vyzedesk.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.TicketEventRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class TicketWorkflowServiceTest {

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private TicketWorkflowService workflowService;

    @Autowired
    private UserAccountRepository userRepo;

    @Autowired
    private TicketEventRepository eventRepo;

    @Test
    void fullLifecycleTakeEscalateResolveAndCsat() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();

        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Сбой корпоративного VPN", "Не поднимается туннель.", TicketCategory.NETWORK, null);

        ticket = workflowService.takeInProgress(ticket.getId(), petrov);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);

        ticket = workflowService.addComment(ticket.getId(), petrov, "Проверил сертификат.", 15);
        assertThat(ticket.getTimeSpentMinutes()).isEqualTo(15);

        ticket = workflowService.escalateToL3(ticket.getId(), petrov, "Нужна правка маршрутизации на шлюзе.");
        assertThat(ticket.getLineLevel()).isEqualTo(LineLevel.L3);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.ESCALATED);
        assertThat(ticket.getAssignee().getRole()).isEqualTo(Role.ENGINEER_L3);

        UserAccount kuznetsov = ticket.getAssignee();
        ticket = workflowService.resolveTicket(ticket.getId(), kuznetsov, "Маршрут восстановлен.", 25);
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.RESOLVED);
        assertThat(ticket.getTimeSpentMinutes()).isEqualTo(40);
        assertThat(ticket.getResolvedAt()).isNotNull();

        ticket = workflowService.submitCsat(ticket.getId(), ivanov, 5, "Отлично!");
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.CLOSED);
        assertThat(ticket.getCsatRating()).isEqualTo(5);
        assertThat(ticket.getClosedAt()).isNotNull();

        List<TicketEvent> events = eventRepo.findByTicketOrderByCreatedAtAsc(ticket);
        assertThat(events).extracting(TicketEvent::getEventType).contains(
                TicketEventType.CREATED,
                TicketEventType.AUTO_DISPATCHED,
                TicketEventType.ASSIGNED,
                TicketEventType.COMMENT,
                TicketEventType.ESCALATED,
                TicketEventType.RESOLVED,
                TicketEventType.CLOSED
        );
    }

    @Test
    void rejectsInvalidCsatRatingAndUnresolvedTicket() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Запрос ПО", "Нужен редактор PDF.", TicketCategory.SOFTWARE, null);

        assertThatThrownBy(() -> workflowService.submitCsat(ticket.getId(), ivanov, 6, "Too high"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> workflowService.submitCsat(ticket.getId(), ivanov, 5, "Early"))
                .isInstanceOf(IllegalStateException.class);
    }
}
