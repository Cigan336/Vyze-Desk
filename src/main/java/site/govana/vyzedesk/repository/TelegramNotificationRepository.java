package site.govana.vyzedesk.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import site.govana.vyzedesk.domain.TelegramNotification;

import java.util.List;

public interface TelegramNotificationRepository extends JpaRepository<TelegramNotification, Long> {
    List<TelegramNotification> findAllByOrderByCreatedAtDesc();
}
