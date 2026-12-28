package site.govana.vyzedesk.domain;

public enum TicketStatus {
    NEW("Новая"),
    IN_PROGRESS("В работе"),
    WAITING_USER("Ожидает ответа"),
    ESCALATED("Эскалирована"),
    RESOLVED("Решена"),
    CLOSED("Закрыта");

    private final String displayName;

    TicketStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isOpen() {
        return this == NEW || this == IN_PROGRESS || this == WAITING_USER || this == ESCALATED;
    }
}
