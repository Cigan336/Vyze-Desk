package site.govana.vyzedesk.domain;

public enum AssetStatus {
    UP("Работает"),
    DOWN("Недоступен"),
    MAINTENANCE("Обслуживание");

    private final String displayName;

    AssetStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
