package site.govana.vyzedesk.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UiAndWorkflowRegressionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TicketRepository ticketRepo;

    @Autowired
    private UserAccountRepository userRepo;

    @Test
    void loginPageAndStaticAssetsRenderCleanly() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-set-palette=\"mono\"")))
                .andExpect(content().string(containsString("data-set-palette=\"pastel\"")))
                .andExpect(content().string(containsString("data-set-palette=\"ocean\"")))
                .andExpect(content().string(containsString("data-set-palette=\"sage\"")))
                .andExpect(content().string(containsString("value=\"ivanov\"")))
                .andExpect(content().string(containsString("value=\"petrov\"")))
                .andExpect(content().string(containsString("value=\"kuznetsov\"")))
                .andExpect(content().string(containsString("value=\"director\"")))
                .andExpect(content().string(containsString("favicon.svg")));

        mockMvc.perform(get("/css/vyze.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/vyze-theme.js")).andExpect(status().isOk());
        mockMvc.perform(get("/images/favicon.svg")).andExpect(status().isOk());
    }

    @Test
    void ticketsListAndDrawerWorkForEmployeeAndStaff() throws Exception {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        Ticket ownTicket = ticketRepo.findByRequesterOrderByCreatedAtDesc(ivanov).getFirst();

        mockMvc.perform(get("/tickets").with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Мои заявки")))
                .andExpect(content().string(containsString("+ Создать заявку")))
                .andExpect(content().string(containsString("cb-ticket-sheet")))
                .andExpect(content().string(not(containsString("Проактивные (мониторинг)"))));

        mockMvc.perform(get("/tickets").with(user("director").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Очередь заявок")))
                .andExpect(content().string(containsString("cb-orders-kpi")))
                .andExpect(content().string(containsString("cb-ticket-sheet")));

        mockMvc.perform(get("/tickets")
                        .param("status", "IN_PROGRESS")
                        .param("q", "монитор")
                        .with(user("director").roles("MANAGER")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/tickets/" + ownTicket.getId() + "/drawer")
                        .param("returnTo", "tickets")
                        .with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("cb-stepper")))
                .andExpect(content().string(containsString("data-sheet-tab=\"chat\"")))
                .andExpect(content().string(containsString("data-sheet-tab=\"activity\"")));

        mockMvc.perform(get("/tickets/" + ownTicket.getId() + "/drawer")
                        .param("returnTo", "tickets")
                        .with(user("director").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("cb-stepper")))
                .andExpect(content().string(containsString("data-sheet-tab=\"chat\"")))
                .andExpect(content().string(containsString("data-sheet-tab=\"activity\"")));
    }

    @Test
    void workspaceBoardRendersColumnsAndFilter() throws Exception {
        mockMvc.perform(get("/workspace").with(user("director").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("cb-ticket-sheet")));

        mockMvc.perform(get("/workspace").param("mine", "true").with(user("director").roles("MANAGER")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/workspace").with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isOk());
    }

    @Test
    void settingsProfileAndManagerTeamFlowWorks() throws Exception {
        mockMvc.perform(get("/settings").with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/settings").param("tab", "notifications").with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/settings/profile")
                        .with(user("ivanov").roles("EMPLOYEE"))
                        .with(csrf())
                        .param("fullName", "Иван Иванов Обновлён")
                        .param("email", "ivanov@vyze.local")
                        .param("department", "Бухгалтерия"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/settings?tab=profile"))
                .andExpect(flash().attributeExists("success"));

        mockMvc.perform(get("/settings").param("tab", "team").with(user("director").roles("MANAGER")))
                .andExpect(status().isOk());

        mockMvc.perform(post("/settings/team/add")
                        .with(user("director").roles("MANAGER"))
                        .with(csrf())
                        .param("username", "neweng")
                        .param("fullName", "Новый Инженер")
                        .param("email", "neweng@vyze.local")
                        .param("role", "ENGINEER_L2"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/settings?tab=team"))
                .andExpect(flash().attributeExists("success"));

        UserAccount created = userRepo.findByUsername("neweng").orElseThrow();
        assertThat(created.getFullName()).isEqualTo("Новый Инженер");

        mockMvc.perform(post("/settings/team/" + created.getId() + "/role")
                        .with(user("director").roles("MANAGER"))
                        .with(csrf())
                        .param("role", "ENGINEER_L3"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/settings?tab=team"))
                .andExpect(flash().attributeExists("success"));
    }

    @Test
    void analyticsPageContainsCorbelVisualsAndApiSummary() throws Exception {
        mockMvc.perform(get("/analytics").with(user("director").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-cb-gauge")))
                .andExpect(content().string(containsString("cb-heat-card")))
                .andExpect(content().string(containsString("cb-cat-donut")))
                .andExpect(content().string(containsString("slaChart")))
                .andExpect(content().string(containsString("engineerChart")))
                .andExpect(content().string(containsString("faultyAssetsChart")))
                .andExpect(content().string(containsString("effortChart")));

        mockMvc.perform(get("/api/analytics/summary").with(user("director").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slaCompliancePercent").exists())
                .andExpect(jsonPath("$.engineerKpis").isArray())
                .andExpect(jsonPath("$.faultyAssets").isArray());
    }
}
