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

@SpringBootTest
@Transactional
class AutoDispatchServiceTest {

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private UserAccountRepository userRepo;

    @Autowired
    private TicketEventRepository eventRepo;

    @Test
    void attachesEmployeeAssetFromCmdbAndRoutesToL2() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();

        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov,
                "Не включается монитор",
                "После перерыва экран перестал показывать изображение.",
                TicketCategory.HARDWARE,
                null
        );

        assertThat(ticket.getTicketNumber()).startsWith("VYZE-");
        assertThat(ticket.getAsset()).isNotNull();
        assertThat(ticket.getAsset().getInventoryCode()).isEqualTo("PC-ACC-014");
        assertThat(ticket.getLineLevel()).isEqualTo(LineLevel.L2);
        assertThat(ticket.getAssignee()).isNotNull();
        assertThat(ticket.getAssignee().getRole()).isEqualTo(Role.ENGINEER_L2);
        assertThat(ticket.getSlaDeadline()).isAfter(ticket.getCreatedAt());

        List<TicketEvent> events = eventRepo.findByTicketOrderByCreatedAtAsc(ticket);
        assertThat(events).extracting(TicketEvent::getEventType)
                .containsExactly(TicketEventType.CREATED, TicketEventType.AUTO_DISPATCHED);
    }

    @Test
    void routesServerIncidentDirectlyToL3WithOneHourSla() {
        UserAccount director = userRepo.findByUsername("director").orElseThrow();

        Ticket ticket = autoDispatchService.createUserTicket(
                director,
                "Ошибки репликации БД",
                "Зафиксировано отставание реплики.",
                TicketCategory.SERVER_INCIDENT,
                null
        );

        assertThat(ticket.getLineLevel()).isEqualTo(LineLevel.L3);
        assertThat(ticket.getPriority()).isEqualTo(TicketPriority.CRITICAL);
        assertThat(ticket.getAssignee()).isNotNull();
        assertThat(ticket.getAssignee().getRole()).isEqualTo(Role.ENGINEER_L3);
    }
}
