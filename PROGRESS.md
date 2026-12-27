# Прогресс разработки Vyze Desk

## Текущий статус
- **Этап 6:** создание веб-интерфейса (Thymeleaf + HTMX, стили Graphite IT Ops + Light тема, разделы заявок, CMDB и правил маршрутизации).

## Выполненные этапы
- **Этап 1:** репозиторий Git инициализирован (`origin` → `https://github.com/Cigan336/Vyze-Desk.git`), созданы `.gitignore`, `.env.example`, `AGENTS.md`, `SPEC.md`, `PLAN.md`, `PROGRESS.md`, `README.md` со сравнением конкурентов.
- **Этап 2:** развёрнут каркас Spring Boot 4.2.1 (Java 25, Maven Wrapper), профили `dev` (H2) и `prod` (PostgreSQL), `VyzeProperties`, `SchedulingConfig`. Стартовый тест контекста зелёный (`BUILD SUCCESS`).
- **Этап 3:** созданы 10 enum'ов, 6 JPA-сущностей (`UserAccount`, `Asset`, `RoutingRule`, `Ticket`, `TicketEvent`, `TelegramNotification`), 6 репозиториев, `PasswordConfig` и `DemoDataSeeder` (6 пользователей, 8 активов CMDB, 5 правил, 14 заявок, 3 Telegram-уведомления). Тест зелёный.
- **Этап 4:** реализованы `AutoDispatchService`, `TicketWorkflowService`, `AnalyticsService`, `TelegramNotificationPublisher` + `DatabaseOnlyNotificationPublisher`. Все 6 JUnit 5 тестов зелёные (`BUILD SUCCESS`).
- **Этап 5:** настроены `SecurityConfig`, `CustomUserDetailsService`, `GlobalModelAdvice`, `/health`, `/login` с 4 кнопками быстрого демо-входа. Все 9 тестов (включая `SecurityAccessTest`) зелёные.

## Принятые архитектурные решения
- Чистый Java-монолит: **Java 25 LTS + Spring Boot 4.2.1 + Thymeleaf + HTMX + Chart.js**.
- База данных: **H2** (in-memory для локальной разработки и тестов) и **PostgreSQL 16** (Docker prod).
- Вход: настоящий **Spring Security** с BCrypt + 4 кнопки быстрого демо-входа на `/login` для удобной проверки.
- Telegram: реальный Bot API через `java.net.http.HttpClient` с поддержкой прокси `https://tg-api.govana.site` + встроенный веб-симулятор `/telegram-sim`.
- UI: тёмная тема **Graphite IT Ops** по умолчанию + переключатель на светлую тему в шапке.
- Целевой поддомен публикации: `https://servicedesk.govana.site`.
