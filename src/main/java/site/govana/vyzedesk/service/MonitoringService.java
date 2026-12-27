package site.govana.vyzedesk.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.Asset;
import site.govana.vyzedesk.domain.AssetStatus;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.repository.TicketRepository;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class MonitoringService {

    private static final Logger log = LoggerFactory.getLogger(MonitoringService.class);

    private final AssetRepository assetRepo;
    private final TicketRepository ticketRepo;
    private final AutoDispatchService autoDispatchService;
    private final HttpClient httpClient;

    public MonitoringService(AssetRepository assetRepo,
                             TicketRepository ticketRepo,
                             AutoDispatchService autoDispatchService) {
        this.assetRepo = assetRepo;
        this.ticketRepo = ticketRepo;
        this.autoDispatchService = autoDispatchService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
    }

    @Scheduled(fixedDelayString = "${vyze.monitoring.interval-ms:30000}", initialDelay = 15000)
    @Transactional
    public void runScheduledCheck() {
        List<Asset> assets = assetRepo.findByMonitoringEnabledTrue();
        for (Asset asset : assets) {
            checkAsset(asset);
        }
    }

    @Transactional
    public Optional<Ticket> checkAsset(Asset asset) {
        boolean healthy = !asset.isSimulatedDown() && probeEndpoint(asset.getMonitorUrl());
        asset.setLastCheckedAt(LocalDateTime.now());
        asset.setStatus(healthy ? AssetStatus.UP : AssetStatus.DOWN);
        assetRepo.save(asset);

        if (!healthy) {
            boolean hasOpenIncident = ticketRepo.existsByAssetAndStatusIn(asset, AutoDispatchService.OPEN_STATUSES);
            if (!hasOpenIncident) {
                String reason = asset.isSimulatedDown()
                        ? "Симулированный отказ узла для проверки проактивного мониторинга."
                        : "Узел перестал отвечать на проверку доступности (" + asset.getMonitorUrl() + ").";
                Ticket created = autoDispatchService.createProactiveIncident(asset, reason);
                log.info("Проактивно создан инцидент {} для узла {}", created.getTicketNumber(), asset.getInventoryCode());
                return Optional.of(created);
            }
        }
        return Optional.empty();
    }

    @Transactional
    public Optional<Ticket> simulateOutage(Long assetId) {
        Asset asset = assetRepo.findById(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Актив с ID " + assetId + " не найден."));
        asset.setSimulatedDown(true);
        asset.setMonitoringEnabled(true);
        assetRepo.save(asset);
        return checkAsset(asset);
    }

    @Transactional
    public Asset recoverNode(Long assetId) {
        Asset asset = assetRepo.findById(assetId)
                .orElseThrow(() -> new IllegalArgumentException("Актив с ID " + assetId + " не найден."));
        asset.setSimulatedDown(false);
        asset.setStatus(AssetStatus.UP);
        asset.setLastCheckedAt(LocalDateTime.now());
        return assetRepo.save(asset);
    }

    private boolean probeEndpoint(String monitorUrl) {
        if (monitorUrl == null || monitorUrl.isBlank()) {
            return true;
        }
        String target = monitorUrl.trim();
        try {
            if (target.startsWith("http://") || target.startsWith("https://")) {
                HttpRequest req = HttpRequest.newBuilder(URI.create(target))
                        .timeout(Duration.ofSeconds(2))
                        .GET()
                        .build();
                HttpResponse<Void> resp = httpClient.send(req, HttpResponse.BodyHandlers.discarding());
                return resp.statusCode() < 500;
            }
            // tcp://host:port или host:port
            String clean = target.startsWith("tcp://") ? target.substring(6) : target;
            String[] parts = clean.split(":");
            if (parts.length == 2) {
                int port = Integer.parseInt(parts[1]);
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress(parts[0], port), 2000);
                    return true;
                }
            }
            return true;
        } catch (Exception ex) {
            log.debug("Probe failed for {}: {}", target, ex.getMessage());
            return false;
        }
    }
}
