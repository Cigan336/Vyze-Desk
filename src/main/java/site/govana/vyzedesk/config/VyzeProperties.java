package site.govana.vyzedesk.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "vyze")
public class VyzeProperties {

    private Monitoring monitoring = new Monitoring();
    private Telegram telegram = new Telegram();
    private Storage storage = new Storage();

    public Monitoring getMonitoring() {
        return monitoring;
    }

    public void setMonitoring(Monitoring monitoring) {
        this.monitoring = monitoring;
    }

    public Telegram getTelegram() {
        return telegram;
    }

    public void setTelegram(Telegram telegram) {
        this.telegram = telegram;
    }

    public Storage getStorage() {
        return storage;
    }

    public void setStorage(Storage storage) {
        this.storage = storage;
    }

    public static class Storage {
        private String uploadsDir = "./data/uploads";

        public String getUploadsDir() {
            return uploadsDir;
        }

        public void setUploadsDir(String uploadsDir) {
            this.uploadsDir = uploadsDir;
        }
    }

    public static class Monitoring {
        private boolean enabled = true;
        private long intervalMs = 30000;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public long getIntervalMs() {
            return intervalMs;
        }

        public void setIntervalMs(long intervalMs) {
            this.intervalMs = intervalMs;
        }
    }

    public static class Telegram {
        private String botToken = "";
        private String apiBaseUrl = "https://tg-api.govana.site";
        private String defaultChatId = "";
        private boolean pollingEnabled = false;
        private long pollingIntervalMs = 5000;

        public String getBotToken() {
            return botToken;
        }

        public void setBotToken(String botToken) {
            this.botToken = botToken;
        }

        public String getApiBaseUrl() {
            return apiBaseUrl;
        }

        public void setApiBaseUrl(String apiBaseUrl) {
            this.apiBaseUrl = apiBaseUrl;
        }

        public String getDefaultChatId() {
            return defaultChatId;
        }

        public void setDefaultChatId(String defaultChatId) {
            this.defaultChatId = defaultChatId;
        }

        public boolean isPollingEnabled() {
            return pollingEnabled;
        }

        public void setPollingEnabled(boolean pollingEnabled) {
            this.pollingEnabled = pollingEnabled;
        }

        public long getPollingIntervalMs() {
            return pollingIntervalMs;
        }

        public void setPollingIntervalMs(long pollingIntervalMs) {
            this.pollingIntervalMs = pollingIntervalMs;
        }

        public boolean isConfigured() {
            return botToken != null && !botToken.isBlank();
        }
    }
}
