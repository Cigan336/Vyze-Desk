package site.govana.vyzedesk.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.AssetRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class MonitoringServiceTest {

    @Autowired
    private MonitoringService monitoringService;

    @Autowired
    private AssetRepository assetRepo;

    @Test
    void outageCreatesSingleCriticalTicketAndRecoveryRestoresNode() {
        Asset erp = assetRepo.findByInventoryCode("SRV-ERP-01").orElseThrow();
        assertThat(erp.getStatus()).isEqualTo(AssetStatus.UP);

        Optional<Ticket> first = monitoringService.simulateOutage(erp.getId());
        assertThat(first).isPresent();
        Ticket ticket = first.get();
        assertThat(ticket.getPriority()).isEqualTo(TicketPriority.CRITICAL);
        assertThat(ticket.getLineLevel()).isEqualTo(LineLevel.L3);
        assertThat(ticket.getSource()).isEqualTo(TicketSource.PROACTIVE_MONITORING);
        assertThat(assetRepo.findById(erp.getId()).orElseThrow().getStatus()).isEqualTo(AssetStatus.DOWN);

        // Повторный опрос не должен создавать дубль заявки
        Optional<Ticket> duplicate = monitoringService.checkAsset(assetRepo.findById(erp.getId()).orElseThrow());
        assertThat(duplicate).isEmpty();

        // Восстановление возвращает UP
        Asset recovered = monitoringService.recoverNode(erp.getId());
        assertThat(recovered.getStatus()).isEqualTo(AssetStatus.UP);
        assertThat(recovered.isSimulatedDown()).isFalse();
    }
}
