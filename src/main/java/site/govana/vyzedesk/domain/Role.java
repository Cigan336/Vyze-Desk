package site.govana.vyzedesk.domain;

public enum Role {
    EMPLOYEE("Сотрудник"),
    ENGINEER_L2("Инженер L2"),
    ENGINEER_L3("Инженер L3"),
    MANAGER("ИТ-руководитель");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isEngineer() {
        return this == ENGINEER_L2 || this == ENGINEER_L3;
    }

    public boolean isStaff() {
        return this == ENGINEER_L2 || this == ENGINEER_L3 || this == MANAGER;
    }
}
