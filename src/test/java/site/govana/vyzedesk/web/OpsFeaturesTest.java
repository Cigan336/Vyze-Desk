package site.govana.vyzedesk.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.repository.AssetRepository;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class OpsFeaturesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AssetRepository assetRepo;

    @Test
    @WithMockUser(username = "director", roles = {"MANAGER"})
    void managerCanOpenAssetHistoryAndExportCsv() throws Exception {
        Asset erp = assetRepo.findByInventoryCode("SRV-ERP-01").orElseThrow();

        mockMvc.perform(get("/cmdb/" + erp.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("История поломок")))
                .andExpect(content().string(containsString("SRV-ERP-01")));

        mockMvc.perform(get("/analytics/export.csv"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andExpect(header().string("Content-Disposition", containsString("vyze-sla-report.csv")))
                .andExpect(content().string(containsString("Соблюдение SLA")));
    }

    @Test
    @WithMockUser(username = "ivanov", roles = {"EMPLOYEE"})
    void employeeCannotAccessAssetDetailOrCsvExport() throws Exception {
        Asset erp = assetRepo.findByInventoryCode("SRV-ERP-01").orElseThrow();

        mockMvc.perform(get("/cmdb/" + erp.getId()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/analytics/export.csv"))
                .andExpect(status().isForbidden());
    }
}
