package site.govana.vyzedesk.web;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import site.govana.vyzedesk.service.AnalyticsService;

import java.nio.charset.StandardCharsets;

@Controller
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics")
    public String dashboard(Model model) {
        model.addAttribute("dashboard", analyticsService.buildDashboard());
        model.addAttribute("activity", analyticsService.buildActivityBreakdown());
        return "analytics/dashboard";
    }

    @GetMapping("/api/analytics/summary")
    @ResponseBody
    public AnalyticsService.AnalyticsDashboardDto summary() {
        return analyticsService.buildDashboard();
    }

    @GetMapping("/analytics/export.csv")
    public ResponseEntity<byte[]> exportCsv() {
        AnalyticsService.AnalyticsDashboardDto d = analyticsService.buildDashboard();
        StringBuilder csv = new StringBuilder();
        csv.append('\uFEFF'); // UTF-8 BOM для Excel
        csv.append("Сводка SLA и KPI\n");
        csv.append("Показатель;Значение\n");
        csv.append("Всего заявок;").append(d.totalTickets()).append('\n');
        csv.append("Открытые;").append(d.openTickets()).append('\n');
        csv.append("Соблюдение SLA (%);").append(d.slaCompliancePercent()).append('\n');
        csv.append("В срок SLA;").append(d.slaMetCount()).append('\n');
        csv.append("Просрочено SLA;").append(d.slaBreachedCount()).append('\n');
        csv.append("Среднее время решения (мин);").append(d.avgResolutionMinutes()).append('\n');
        csv.append("Средний CSAT;").append(d.avgCsat()).append('\n');

        csv.append("\nKPI инженеров\n");
        csv.append("Инженер;Роль;Закрыто;Открыто;Средний CSAT;Трудозатраты (мин)\n");
        for (AnalyticsService.EngineerKpiDto e : d.engineerKpis()) {
            csv.append(safe(e.fullName())).append(';')
                    .append(safe(e.roleLabel())).append(';')
                    .append(e.resolvedCount()).append(';')
                    .append(e.openCount()).append(';')
                    .append(e.avgCsat()).append(';')
                    .append(e.totalMinutes()).append('\n');
        }

        csv.append("\nПроблемное оборудование CMDB\n");
        csv.append("Инв. номер;Устройство;Тип;Инцидентов;Трудозатраты (мин)\n");
        for (AnalyticsService.FaultyAssetDto a : d.faultyAssets()) {
            csv.append(safe(a.inventoryCode())).append(';')
                    .append(safe(a.name())).append(';')
                    .append(safe(a.assetType())).append(';')
                    .append(a.incidentCount()).append(';')
                    .append(a.totalMinutes()).append('\n');
        }

        byte[] bytes = csv.toString().getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("vyze-sla-report.csv").build().toString())
                .body(bytes);
    }

    private String safe(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.replace(";", ",").replace("\n", " ").replace("\r", "");
        if (!cleaned.isEmpty()) {
            char first = cleaned.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t') {
                return "'" + cleaned;
            }
        }
        return cleaned;
    }
}
