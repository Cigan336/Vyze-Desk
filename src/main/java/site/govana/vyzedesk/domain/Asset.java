package site.govana.vyzedesk.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "assets")
public class Asset {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 48)
    private String inventoryCode;

    @Column(nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AssetType assetType;

    @Column(nullable = false, length = 64)
    private String ipAddress;

    @Column(length = 128)
    private String cpu;

    private Integer ramGb;

    @Column(length = 128)
    private String osName;

    @Column(length = 128)
    private String location;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "owner_id")
    private UserAccount owner;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private AssetStatus status = AssetStatus.UP;

    @Column(nullable = false)
    private boolean monitoringEnabled = false;

    @Column(length = 256)
    private String monitorUrl;

    @Column(nullable = false)
    private boolean simulatedDown = false;

    private LocalDateTime lastCheckedAt;

    protected Asset() {
    }

    public Asset(String inventoryCode, String name, AssetType assetType, String ipAddress,
                 String cpu, Integer ramGb, String osName, String location,
                 UserAccount owner, AssetStatus status, boolean monitoringEnabled, String monitorUrl) {
        this.inventoryCode = inventoryCode;
        this.name = name;
        this.assetType = assetType;
        this.ipAddress = ipAddress;
        this.cpu = cpu;
        this.ramGb = ramGb;
        this.osName = osName;
        this.location = location;
        this.owner = owner;
        this.status = status;
        this.monitoringEnabled = monitoringEnabled;
        this.monitorUrl = monitorUrl;
        this.simulatedDown = false;
        this.lastCheckedAt = LocalDateTime.now();
    }

    public String getHardwareSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append(inventoryCode).append(" · ").append(ipAddress);
        if (cpu != null && !cpu.isBlank()) {
            sb.append(" · ").append(cpu);
        }
        if (ramGb != null) {
            sb.append(" / ").append(ramGb).append(" ГБ RAM");
        }
        if (osName != null && !osName.isBlank()) {
            sb.append(" · ").append(osName);
        }
        return sb.toString();
    }

    public Long getId() {
        return id;
    }

    public String getInventoryCode() {
        return inventoryCode;
    }

    public String getName() {
        return name;
    }

    public AssetType getAssetType() {
        return assetType;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getCpu() {
        return cpu;
    }

    public Integer getRamGb() {
        return ramGb;
    }

    public String getOsName() {
        return osName;
    }

    public String getLocation() {
        return location;
    }

    public UserAccount getOwner() {
        return owner;
    }

    public void setOwner(UserAccount owner) {
        this.owner = owner;
    }

    public AssetStatus getStatus() {
        return status;
    }

    public void setStatus(AssetStatus status) {
        this.status = status;
    }

    public boolean isMonitoringEnabled() {
        return monitoringEnabled;
    }

    public void setMonitoringEnabled(boolean monitoringEnabled) {
        this.monitoringEnabled = monitoringEnabled;
    }

    public String getMonitorUrl() {
        return monitorUrl;
    }

    public void setMonitorUrl(String monitorUrl) {
        this.monitorUrl = monitorUrl;
    }

    public boolean isSimulatedDown() {
        return simulatedDown;
    }

    public void setSimulatedDown(boolean simulatedDown) {
        this.simulatedDown = simulatedDown;
    }

    public LocalDateTime getLastCheckedAt() {
        return lastCheckedAt;
    }

    public void setLastCheckedAt(LocalDateTime lastCheckedAt) {
        this.lastCheckedAt = lastCheckedAt;
    }
}
