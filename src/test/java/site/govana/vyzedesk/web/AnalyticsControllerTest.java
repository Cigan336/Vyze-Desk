package site.govana.vyzedesk.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AnalyticsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser(username = "director", roles = {"MANAGER"})
    void managerCanLoadDashboardAndSummaryJson() throws Exception {
        mockMvc.perform(get("/analytics"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/analytics/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTickets").isNumber())
                .andExpect(jsonPath("$.slaCompliancePercent").isNumber())
                .andExpect(jsonPath("$.engineerKpis").isArray())
                .andExpect(jsonPath("$.faultyAssets").isArray());
    }

    @Test
    @WithMockUser(username = "ivanov", roles = {"EMPLOYEE"})
    void employeeCannotAccessAnalyticsApi() throws Exception {
        mockMvc.perform(get("/api/analytics/summary"))
                .andExpect(status().isForbidden());
    }
}
