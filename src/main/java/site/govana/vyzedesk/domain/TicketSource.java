package site.govana.vyzedesk.domain;

public enum TicketSource {
    USER("Пользователь"),
    PROACTIVE_MONITORING("Мониторинг");

    private final String displayName;

    TicketSource(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
