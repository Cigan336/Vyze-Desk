package site.govana.vyzedesk.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.config.VyzeProperties;
import site.govana.vyzedesk.domain.TelegramNotification;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.TelegramNotificationRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service("telegramBotService")
@Primary
public class TelegramBotService implements TelegramNotificationPublisher {

    private static final Logger log = LoggerFactory.getLogger(TelegramBotService.class);

    private final TelegramNotificationRepository telegramRepo;
    private final UserAccountRepository userRepo;
    private final TicketWorkflowService workflowService;
    private final VyzeProperties properties;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicLong lastUpdateId = new AtomicLong(0);

    public TelegramBotService(TelegramNotificationRepository telegramRepo,
                              UserAccountRepository userRepo,
                              @Lazy TicketWorkflowService workflowService,
                              VyzeProperties properties) {
        this.telegramRepo = telegramRepo;
        this.userRepo = userRepo;
        this.workflowService = workflowService;
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    @Transactional
    public void publishTicketEvent(Ticket ticket, UserAccount recipient, String heading, String details) {
        String text = "[" + ticket.getTicketNumber() + "] " + heading + "\n" + details;
        String chatId = resolveChatId(recipient);
        boolean delivered = false;

        if (properties.getTelegram().isConfigured() && chatId != null && !chatId.isBlank() && !chatId.startsWith("demo-")) {
            delivered = sendMessageWithButtons(chatId, text, ticket.getId());
        }

        telegramRepo.save(new TelegramNotification(
                ticket, recipient, chatId, text, delivered, LocalDateTime.now()
        ));
    }

    @Transactional
    public Ticket handleCallback(Long notificationId, String action, UserAccount actor) {
        TelegramNotification notification = telegramRepo.findById(notificationId)
                .orElseThrow(() -> new IllegalArgumentException("Уведомление с ID " + notificationId + " не найдено."));
        Ticket ticket = notification.getTicket();
        String normalized = action != null ? action.trim().toLowerCase() : "";

        Ticket updated = applyTicketAction(ticket.getId(), normalized, actor);
        String actionLabel = switch (normalized) {
            case "take" -> "Взято в работу";
            case "resolve" -> "Отмечено решённым";
            case "escalate" -> "Эскалировано на L3";
            default -> normalized;
        };
        notification.setActionTaken(actionLabel + (actor != null ? " (" + actor.getFullName() + ")" : ""));
        telegramRepo.save(notification);
        return updated;
    }

    @Transactional
    public Ticket applyTicketAction(Long ticketId, String action, UserAccount actor) {
        return switch (action) {
            case "take" -> workflowService.takeInProgress(ticketId, actor);
            case "resolve" -> workflowService.resolveTicket(ticketId, actor, "Выполнено с мобильного (Telegram).", 15);
            case "escalate" -> workflowService.escalateToL3(ticketId, actor, "Эскалировано инженером из Telegram.");
            default -> throw new IllegalArgumentException("Неизвестное действие Telegram: " + action);
        };
    }

    @Scheduled(fixedDelayString = "${vyze.telegram.polling-interval-ms:5000}", initialDelay = 10000)
    public void pollUpdates() {
        VyzeProperties.Telegram tg = properties.getTelegram();
        if (!tg.isConfigured() || !tg.isPollingEnabled()) {
            return;
        }
        try {
            String url = buildApiUrl("getUpdates") + "?timeout=0&offset=" + (lastUpdateId.get() + 1);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(10))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null) {
                return;
            }
            processUpdatesJson(resp.body());
        } catch (Exception ex) {
            log.debug("Telegram polling error: {}", ex.getMessage());
        }
    }

    void processUpdatesJson(String body) {
        JsonNode root;
        try {
            root = objectMapper.readTree(body);
        } catch (Exception ex) {
            log.warn("Failed to parse Telegram updates JSON: {}", ex.getMessage());
            return;
        }
        JsonNode results = root.get("result");
        if (results == null || !results.isArray()) {
            return;
        }
        for (JsonNode update : results) {
            JsonNode updateIdNode = update.get("update_id");
            if (updateIdNode != null && updateIdNode.canConvertToLong()) {
                lastUpdateId.accumulateAndGet(updateIdNode.asLong(), Math::max);
            }
            JsonNode cb = update.get("callback_query");
            if (cb == null || cb.isNull()) {
                continue;
            }
            String callbackId = textOf(cb, "id");
            String data = textOf(cb, "data");
            String chatId = extractSenderChatId(cb);

            Optional<UserAccount> actorOpt = (chatId != null && !chatId.isBlank())
                    ? userRepo.findByTelegramChatId(chatId)
                    : Optional.empty();
            if (actorOpt.isEmpty() || !actorOpt.get().getRole().isStaff()) {
                log.warn("Ignored unauthorized Telegram callback from chat_id={}", chatId);
                continue;
            }
            if (data != null && data.matches("(?:take|resolve|escalate):\\d+")) {
                String[] parts = data.split(":");
                String action = parts[0];
                Long ticketId = Long.parseLong(parts[1]);
                try {
                    applyTicketAction(ticketId, action, actorOpt.get());
                } catch (RuntimeException ex) {
                    log.warn("Telegram callback {} failed: {}", data, ex.getMessage());
                }
            }
            if (callbackId != null && !callbackId.isBlank() && properties.getTelegram().isConfigured()) {
                answerCallbackQuery(callbackId);
            }
        }
    }

    private String extractSenderChatId(JsonNode cb) {
        JsonNode msgChat = cb.path("message").path("chat").get("id");
        if (msgChat != null && !msgChat.isNull()) {
            return msgChat.asString();
        }
        JsonNode fromId = cb.path("from").get("id");
        if (fromId != null && !fromId.isNull()) {
            return fromId.asString();
        }
        return null;
    }

    private String textOf(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child != null && !child.isNull()) ? child.asString() : null;
    }

    private boolean sendMessageWithButtons(String chatId, String text, Long ticketId) {
        try {
            String json = """
                    {"chat_id":"%s","text":"%s","reply_markup":{"inline_keyboard":[[{"text":"Взять в работу","callback_data":"take:%d"},{"text":"Решено","callback_data":"resolve:%d"}],[{"text":"Эскалация на L3","callback_data":"escalate:%d"}]]}}
                    """.formatted(escapeJson(chatId), escapeJson(text), ticketId, ticketId, ticketId);

            HttpRequest req = HttpRequest.newBuilder(URI.create(buildApiUrl("sendMessage")))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return true;
            }
            log.warn("Telegram sendMessage returned status {}", resp.statusCode());
            return false;
        } catch (Exception ex) {
            log.warn("Telegram sendMessage failed: {}", ex.getMessage());
            return false;
        }
    }

    private void answerCallbackQuery(String callbackQueryId) {
        try {
            String json = "{\"callback_query_id\":\"" + escapeJson(callbackQueryId) + "\",\"text\":\"Готово\"}";
            HttpRequest req = HttpRequest.newBuilder(URI.create(buildApiUrl("answerCallbackQuery")))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            httpClient.send(req, HttpResponse.BodyHandlers.discarding());
        } catch (Exception ex) {
            log.debug("answerCallbackQuery failed: {}", ex.getMessage());
        }
    }

    public List<TelegramNotification> getAllNotifications() {
        return telegramRepo.findAllByOrderByCreatedAtDesc();
    }

    public boolean isExternalTelegramConfigured() {
        return properties.getTelegram().isConfigured();
    }

    public String getApiBaseUrl() {
        return properties.getTelegram().getApiBaseUrl();
    }

    private String resolveChatId(UserAccount recipient) {
        if (recipient != null && recipient.getTelegramChatId() != null && !recipient.getTelegramChatId().isBlank()) {
            return recipient.getTelegramChatId();
        }
        return properties.getTelegram().getDefaultChatId();
    }

    private String buildApiUrl(String method) {
        String base = properties.getTelegram().getApiBaseUrl();
        if (base == null || base.isBlank()) {
            base = "https://tg-api.govana.site";
        }
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/bot" + properties.getTelegram().getBotToken() + "/" + method;
    }

    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "")
                .replace("\n", "\\n");
    }
}
