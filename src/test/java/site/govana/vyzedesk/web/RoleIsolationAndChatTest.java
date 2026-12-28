package site.govana.vyzedesk.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketCategory;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.UserAccountRepository;
import site.govana.vyzedesk.service.AutoDispatchService;
import site.govana.vyzedesk.service.TicketChatService;
import site.govana.vyzedesk.service.TicketWorkflowService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoleIsolationAndChatTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private TicketWorkflowService workflowService;

    @Autowired
    private TicketChatService chatService;

    @Autowired
    private UserAccountRepository userRepo;

    @Test
    @WithMockUser(username = "ivanov", roles = {"EMPLOYEE"})
    void employeeCannotAccessCmdb() throws Exception {
        mockMvc.perform(get("/cmdb"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "smirnova", roles = {"EMPLOYEE"})
    void employeeCannotViewAnotherEmployeesTicket() throws Exception {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Личная заявка Иванова", "Проверка изоляции", TicketCategory.SOFTWARE, null);

        mockMvc.perform(get("/tickets/" + ticket.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "petrov", roles = {"ENGINEER_L2"})
    void engineerCannotOpenCreateTicketPage() throws Exception {
        mockMvc.perform(get("/tickets/new"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "director", roles = {"MANAGER"})
    void managerCannotOpenCreateTicketPage() throws Exception {
        mockMvc.perform(get("/tickets/new"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "ivanov", roles = {"EMPLOYEE"})
    void chatOpensOnlyAfterEngineerTakesTicketInProgress() throws Exception {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();

        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Не работает сканер", "Нужна помощь с драйвером", TicketCategory.HARDWARE, null);

        assertThatThrownBy(() -> chatService.sendMessage(ticket.getId(), ivanov, "Привет"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("примет заявку в работу");

        workflowService.takeInProgress(ticket.getId(), petrov);
        chatService.sendMessage(ticket.getId(), petrov, "Взял заявку, проверяю драйвер.");
        chatService.sendMessage(ticket.getId(), ivanov, "Спасибо, жду!");

        assertThat(chatService.getMessages(ticket.getId(), ivanov)).hasSize(2);

        mockMvc.perform(get("/tickets/" + ticket.getId() + "/chat"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("проверяю драйвер")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Спасибо, жду!")));
    }
}
