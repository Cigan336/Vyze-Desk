package site.govana.vyzedesk.domain;

public enum AssetType {
    PC("Рабочий ПК"),
    LAPTOP("Ноутбук"),
    SERVER("Сервер"),
    NETWORK_NODE("Сетевой узел"),
    PRINTER("Принтер");

    private final String displayName;

    AssetType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
