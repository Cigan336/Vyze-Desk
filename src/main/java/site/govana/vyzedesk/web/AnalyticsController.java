package site.govana.vyzedesk.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import site.govana.vyzedesk.service.AnalyticsService;

@Controller
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics")
    public String dashboard(Model model) {
        model.addAttribute("dashboard", analyticsService.buildDashboard());
        return "analytics/dashboard";
    }

    @GetMapping("/api/analytics/summary")
    @ResponseBody
    public AnalyticsService.AnalyticsDashboardDto summary() {
        return analyticsService.buildDashboard();
    }
}
