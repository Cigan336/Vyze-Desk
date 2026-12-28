package site.govana.vyzedesk.domain;

public enum TicketEventType {
    CREATED("Создана"),
    AUTO_DISPATCHED("Авто-диспетчеризация"),
    ASSIGNED("Взята в работу"),
    COMMENT("Комментарий"),
    ESCALATED("Эскалация"),
    RESOLVED("Решена"),
    CLOSED("Закрыта"),
    PROACTIVE_ALERT("Проактивный алерт"),
    WAITING_USER("Пауза SLA — ждём ответ"),
    SLA_ALERT("Алерт SLA");

    private final String displayName;

    TicketEventType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
