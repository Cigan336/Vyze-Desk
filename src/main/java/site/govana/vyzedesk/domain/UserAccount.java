package site.govana.vyzedesk.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "user_accounts")
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String username;

    @Column(nullable = false, length = 128)
    private String passwordHash;

    @Column(nullable = false, length = 128)
    private String fullName;

    @Column(nullable = false, length = 128)
    private String department;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Role role;

    @Enumerated(EnumType.STRING)
    @Column(length = 32)
    private Specialization specialization;

    @Column(length = 64)
    private String telegramChatId;

    protected UserAccount() {
    }

    public UserAccount(String username, String passwordHash, String fullName, String department,
                       Role role, Specialization specialization, String telegramChatId) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.department = department;
        this.role = role;
        this.specialization = specialization;
        this.telegramChatId = telegramChatId;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public String getDepartment() {
        return department;
    }

    public Role getRole() {
        return role;
    }

    public Specialization getSpecialization() {
        return specialization;
    }

    public String getTelegramChatId() {
        return telegramChatId;
    }

    public void setTelegramChatId(String telegramChatId) {
        this.telegramChatId = telegramChatId;
    }
}
