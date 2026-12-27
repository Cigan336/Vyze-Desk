package site.govana.vyzedesk.domain;

public enum Specialization {
    WORKSTATIONS("Рабочие станции"),
    NETWORK("Сети и связь"),
    SERVERS("Серверы и БД"),
    SOFTWARE("ПО и доступы");

    private final String displayName;

    Specialization(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
