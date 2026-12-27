package site.govana.vyzedesk.domain;

public enum LineLevel {
    L1("L1 — Авто-диспетчер"),
    L2("L2 — Профильный инженер"),
    L3("L3 — Старший инженер");

    private final String displayName;

    LineLevel(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
