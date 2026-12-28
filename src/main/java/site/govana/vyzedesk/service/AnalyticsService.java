package site.govana.vyzedesk.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.TicketRepository;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private final TicketRepository ticketRepo;

    public AnalyticsService(TicketRepository ticketRepo) {
        this.ticketRepo = ticketRepo;
    }

    @Transactional(readOnly = true)
    public AnalyticsDashboardDto buildDashboard() {
        List<Ticket> tickets = ticketRepo.findAll();
        long total = tickets.size();
        long open = tickets.stream().filter(t -> t.getStatus().isOpen()).count();
        long resolvedOrClosed = tickets.stream().filter(t -> t.getResolvedAt() != null).count();

        long slaMet = tickets.stream()
                .filter(t -> t.getResolvedAt() != null)
                .filter(t -> !t.getResolvedAt().isAfter(t.getSlaDeadline()))
                .count();
        long slaBreached = resolvedOrClosed - slaMet;
        double slaCompliance = resolvedOrClosed == 0 ? 100.0 : round1((slaMet * 100.0) / resolvedOrClosed);

        double avgResolutionMinutes = tickets.stream()
                .filter(t -> t.getResolvedAt() != null)
                .mapToLong(t -> Math.max(0, Duration.between(t.getCreatedAt(), t.getResolvedAt()).toMinutes()))
                .average()
                .orElse(0.0);

        double avgCsat = tickets.stream()
                .filter(t -> t.getCsatRating() != null)
                .mapToInt(Ticket::getCsatRating)
                .average()
                .orElse(0.0);

        Map<String, Long> lineDistribution = new LinkedHashMap<>();
        for (LineLevel lvl : List.of(LineLevel.L2, LineLevel.L3)) {
            lineDistribution.put(lvl.name(), tickets.stream().filter(t -> t.getLineLevel() == lvl).count());
        }

        // KPI по инженерам
        Map<Long, List<Ticket>> byEngineer = tickets.stream()
                .filter(t -> t.getAssignee() != null)
                .collect(Collectors.groupingBy(t -> t.getAssignee().getId()));
        List<EngineerKpiDto> engineerKpis = byEngineer.values().stream()
                .map(list -> {
                    UserAccount eng = list.getFirst().getAssignee();
                    long closed = list.stream().filter(t -> t.getStatus() == TicketStatus.RESOLVED || t.getStatus() == TicketStatus.CLOSED).count();
                    long active = list.stream().filter(t -> t.getStatus().isOpen()).count();
                    int totalMins = list.stream().mapToInt(Ticket::getTimeSpentMinutes).sum();
                    double csat = list.stream()
                            .filter(t -> t.getCsatRating() != null)
                            .mapToInt(Ticket::getCsatRating)
                            .average()
                            .orElse(0.0);
                    return new EngineerKpiDto(eng.getFullName(), eng.getRole().getDisplayName(),
                            closed, active, round1(csat), totalMins);
                })
                .sorted(Comparator.comparingDouble(EngineerKpiDto::avgCsat).reversed()
                        .thenComparing(Comparator.comparingLong(EngineerKpiDto::resolvedCount).reversed()))
                .toList();

        // Топ самых ломающихся активов CMDB и трудозатраты
        Map<Long, List<Ticket>> byAsset = tickets.stream()
                .filter(t -> t.getAsset() != null)
                .collect(Collectors.groupingBy(t -> t.getAsset().getId()));
        List<FaultyAssetDto> faultyAssets = byAsset.values().stream()
                .map(list -> {
                    Asset asset = list.getFirst().getAsset();
                    long count = list.size();
                    int mins = list.stream().mapToInt(Ticket::getTimeSpentMinutes).sum();
                    return new FaultyAssetDto(asset.getInventoryCode(), asset.getName(),
                            asset.getAssetType().getDisplayName(), count, mins);
                })
                .sorted(Comparator.comparingLong(FaultyAssetDto::incidentCount).reversed()
                        .thenComparing(Comparator.comparingInt(FaultyAssetDto::totalMinutes).reversed()))
                .limit(6)
                .toList();

        return new AnalyticsDashboardDto(
                total, open, slaCompliance, slaMet, slaBreached,
                round1(avgResolutionMinutes), round1(avgCsat),
                lineDistribution, engineerKpis, faultyAssets
        );
    }

    @Transactional(readOnly = true)
    public ActivityBreakdownDto buildActivityBreakdown() {
        List<Ticket> tickets = ticketRepo.findAll();
        int[][] heatmap = new int[4][7];
        int maxCell = 0;

        for (Ticket t : tickets) {
            if (t.getCreatedAt() == null) {
                continue;
            }
            int dayIdx = t.getCreatedAt().getDayOfWeek().getValue() - 1; // Пн=0..Вс=6
            int hour = t.getCreatedAt().getHour();
            int partIdx = hour < 8 ? 0 : (hour < 12 ? 1 : (hour < 16 ? 2 : 3));
            heatmap[partIdx][dayIdx]++;
            if (heatmap[partIdx][dayIdx] > maxCell) {
                maxCell = heatmap[partIdx][dayIdx];
            }
        }

        long total = tickets.size();
        Map<TicketCategory, Long> byCat = tickets.stream()
                .filter(t -> t.getCategory() != null)
                .collect(Collectors.groupingBy(Ticket::getCategory, Collectors.counting()));

        List<CategoryShareDto> categories = byCat.entrySet().stream()
                .sorted(Map.Entry.<TicketCategory, Long>comparingByValue().reversed())
                .map(e -> new CategoryShareDto(
                        e.getKey().getDisplayName(),
                        e.getValue(),
                        total == 0 ? 0 : (int) Math.round((e.getValue() * 100.0) / total)
                ))
                .toList();

        return new ActivityBreakdownDto(heatmap, maxCell, categories, total);
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }

    public record ActivityBreakdownDto(
            int[][] heatmap,
            int heatmapMax,
            List<CategoryShareDto> categories,
            long totalForDonut
    ) {
    }

    public record CategoryShareDto(
            String label,
            long count,
            int percent
    ) {
    }

    public record AnalyticsDashboardDto(
            long totalTickets,
            long openTickets,
            double slaCompliancePercent,
            long slaMetCount,
            long slaBreachedCount,
            double avgResolutionMinutes,
            double avgCsat,
            Map<String, Long> lineDistribution,
            List<EngineerKpiDto> engineerKpis,
            List<FaultyAssetDto> faultyAssets
    ) {
    }

    public record EngineerKpiDto(
            String fullName,
            String roleLabel,
            long resolvedCount,
            long openCount,
            double avgCsat,
            int totalMinutes
    ) {
    }

    public record FaultyAssetDto(
            String inventoryCode,
            String name,
            String assetType,
            long incidentCount,
            int totalMinutes
    ) {
    }
}
