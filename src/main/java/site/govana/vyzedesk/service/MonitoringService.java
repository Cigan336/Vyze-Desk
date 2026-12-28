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

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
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
                .followRedirects(HttpClient.Redirect.NEVER)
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

    public boolean isSafeMonitorUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return true;
        }
        String target = rawUrl.trim();
        String host;
        int port;

        try {
            if (target.startsWith("http://") || target.startsWith("https://") || target.startsWith("tcp://")) {
                URI uri = URI.create(target);
                String scheme = uri.getScheme() != null ? uri.getScheme().toLowerCase(Locale.ROOT) : "";
                if (!scheme.equals("http") && !scheme.equals("https") && !scheme.equals("tcp")) {
                    return false;
                }
                host = uri.getHost();
                port = uri.getPort();
                if (port != -1 && (port < 1 || port > 65535)) {
                    return false;
                }
            } else if (!target.contains("://")) {
                int colon = target.lastIndexOf(':');
                if (colon <= 0 || colon >= target.length() - 1) {
                    return false;
                }
                host = target.substring(0, colon);
                port = Integer.parseInt(target.substring(colon + 1));
                if (port < 1 || port > 65535) {
                    return false;
                }
            } else {
                return false;
            }
        } catch (IllegalArgumentException ex) {
            return false;
        }

        if (host == null || host.isBlank()) {
            return false;
        }
        String normalizedHost = host.toLowerCase(Locale.ROOT);
        if (normalizedHost.startsWith("[") && normalizedHost.endsWith("]")) {
            normalizedHost = normalizedHost.substring(1, normalizedHost.length() - 1);
        }
        if (normalizedHost.equals("localhost")
                || normalizedHost.endsWith(".localhost")
                || normalizedHost.endsWith(".local")
                || normalizedHost.endsWith(".internal")) {
            return false;
        }
        boolean looksLikeIpv6 = normalizedHost.contains(":");
        if (!looksLikeIpv6 && !normalizedHost.contains(".")) {
            return false;
        }

        try {
            InetAddress[] addresses = InetAddress.getAllByName(normalizedHost);
            if (addresses.length == 0) {
                return false;
            }
            for (InetAddress addr : addresses) {
                if (isBlockedAddress(addr)) {
                    return false;
                }
            }
            return true;
        } catch (UnknownHostException ex) {
            return false;
        }
    }

    private boolean isBlockedAddress(InetAddress addr) {
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        byte[] bytes = addr.getAddress();
        if (bytes.length == 4) {
            int b0 = bytes[0] & 0xFF;
            int b1 = bytes[1] & 0xFF;
            int b2 = bytes[2] & 0xFF;
            // 0.0.0.0/8, 100.64.0.0/10 (CGNAT), 192.0.0.0/24, 198.18.0.0/15, 240.0.0.0/4
            if (b0 == 0) return true;
            if (b0 == 100 && (b1 >= 64 && b1 <= 127)) return true;
            if (b0 == 192 && b1 == 0 && b2 == 0) return true;
            if (b0 == 198 && (b1 == 18 || b1 == 19)) return true;
            if (b0 >= 240) return true;
        } else if (bytes.length == 16) {
            // IPv6 Unique Local Address fc00::/7
            if ((bytes[0] & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    private boolean probeEndpoint(String monitorUrl) {
        if (monitorUrl == null || monitorUrl.isBlank()) {
            return true;
        }
        String target = monitorUrl.trim();
        if (!isSafeMonitorUrl(target)) {
            log.warn("Blocked unsafe monitorUrl: {}", target);
            return false;
        }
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
            int colon = clean.lastIndexOf(':');
            if (colon > 0 && colon < clean.length() - 1) {
                String host = clean.substring(0, colon);
                int port = Integer.parseInt(clean.substring(colon + 1));
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress(host, port), 2000);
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
