package site.govana.vyzedesk.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.service.MonitoringService;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MajorIncidentBannerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AssetRepository assetRepo;

    @Autowired
    private MonitoringService monitoringService;

    @Test
    @WithMockUser(username = "ivanov", roles = {"EMPLOYEE"})
    void showsBannerOnlyWhenMonitoredAssetIsDown() throws Exception {
        Asset erp = assetRepo.findByInventoryCode("SRV-ERP-01").orElseThrow();

        mockMvc.perform(get("/tickets"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Известная проблема инфраструктуры"))));

        monitoringService.simulateOutage(erp.getId());

        mockMvc.perform(get("/tickets"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Известная проблема инфраструктуры")))
                .andExpect(content().string(containsString("SRV-ERP-01")));

        monitoringService.recoverNode(erp.getId());

        mockMvc.perform(get("/tickets"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Известная проблема инфраструктуры"))));
    }
}
