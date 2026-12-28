package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.Role;
import site.govana.vyzedesk.domain.Specialization;
import site.govana.vyzedesk.domain.UserAccount;

import java.util.List;
import java.util.Optional;

public interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
    Optional<UserAccount> findByUsername(String username);
    Optional<UserAccount> findByTelegramChatId(String telegramChatId);
    List<UserAccount> findByRole(Role role);
    List<UserAccount> findByRoleAndSpecialization(Role role, Specialization specialization);
}
