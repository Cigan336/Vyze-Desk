package site.govana.vyzedesk.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "routing_rules")
public class RoutingRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 32)
    private TicketCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LineLevel targetLine;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Specialization targetSpecialization;

    @Column(nullable = false)
    private int slaHours;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TicketPriority defaultPriority;

    protected RoutingRule() {
    }

    public RoutingRule(TicketCategory category, LineLevel targetLine, Specialization targetSpecialization,
                       int slaHours, TicketPriority defaultPriority) {
        this.category = category;
        this.targetLine = targetLine;
        this.targetSpecialization = targetSpecialization;
        this.slaHours = slaHours;
        this.defaultPriority = defaultPriority;
    }

    public Long getId() {
        return id;
    }

    public TicketCategory getCategory() {
        return category;
    }

    public LineLevel getTargetLine() {
        return targetLine;
    }

    public void setTargetLine(LineLevel targetLine) {
        this.targetLine = targetLine;
    }

    public Specialization getTargetSpecialization() {
        return targetSpecialization;
    }

    public void setTargetSpecialization(Specialization targetSpecialization) {
        this.targetSpecialization = targetSpecialization;
    }

    public int getSlaHours() {
        return slaHours;
    }

    public void setSlaHours(int slaHours) {
        this.slaHours = slaHours;
    }

    public TicketPriority getDefaultPriority() {
        return defaultPriority;
    }

    public void setDefaultPriority(TicketPriority defaultPriority) {
        this.defaultPriority = defaultPriority;
    }
}
