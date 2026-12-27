package site.govana.vyzedesk.domain;

public enum TicketCategory {
    HARDWARE("Оборудование"),
    NETWORK("Сеть и VPN"),
    SOFTWARE("Программное обеспечение"),
    SERVER_INCIDENT("Серверный инцидент"),
    ACCESS("Доступы и учётные записи");

    private final String displayName;

    TicketCategory(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
