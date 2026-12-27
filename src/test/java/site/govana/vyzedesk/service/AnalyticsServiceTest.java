package site.govana.vyzedesk.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class AnalyticsServiceTest {

    @Autowired
    private AnalyticsService analyticsService;

    @Test
    void calculatesConsistentSlaCsatAndAssetMetricsFromSeedData() {
        AnalyticsService.AnalyticsDashboardDto dto = analyticsService.buildDashboard();

        assertThat(dto.totalTickets()).isGreaterThanOrEqualTo(14);
        assertThat(dto.openTickets()).isGreaterThanOrEqualTo(3);
        assertThat(dto.slaMetCount() + dto.slaBreachedCount()).isGreaterThanOrEqualTo(11);
        assertThat(dto.slaCompliancePercent()).isBetween(0.0, 100.0);
        assertThat(dto.slaBreachedCount()).isEqualTo(2);
        assertThat(dto.avgCsat()).isBetween(4.0, 5.0);
        assertThat(dto.engineerKpis()).isNotEmpty();
        assertThat(dto.faultyAssets()).isNotEmpty();
    }
}
