# Прогресс разработки Vyze Desk

## Текущий статус
- **Все 20 этапов реализованы:** чистый единый стиль **Corbel** с палитрой по умолчанию **Mono + Dark** (архив старого дизайна в Git-теге `v1-graphite`).

## Выполненные этапы
- **Этап 1:** репозиторий Git инициализирован (`origin` → `https://github.com/Cigan336/Vyze-Desk.git`), созданы `.gitignore`, `.env.example`, `AGENTS.md`, `SPEC.md`, `PLAN.md`, `PROGRESS.md`, `README.md` со сравнением конкурентов.
- **Этап 2:** развёрнут каркас Spring Boot 4.2.1 (Java 25, Maven Wrapper), профили `dev` (H2) и `prod` (PostgreSQL), `VyzeProperties`, `SchedulingConfig`. Стартовый тест контекста зелёный (`BUILD SUCCESS`).
- **Этап 3:** созданы 10 enum'ов, 6 JPA-сущностей (`UserAccount`, `Asset`, `RoutingRule`, `Ticket`, `TicketEvent`, `TelegramNotification`), 6 репозиториев, `PasswordConfig` и `DemoDataSeeder` (6 пользователей, 8 активов CMDB, 5 правил, 14 заявок, 3 Telegram-уведомления). Тест зелёный.
- **Этап 4:** реализованы `AutoDispatchService`, `TicketWorkflowService`, `AnalyticsService`, `TelegramNotificationPublisher` + `DatabaseOnlyNotificationPublisher`. Все 6 JUnit 5 тестов зелёные (`BUILD SUCCESS`).
- **Этап 5:** настроены `SecurityConfig`, `CustomUserDetailsService`, `GlobalModelAdvice`, `/health`, `/login` с 4 кнопками быстрого демо-входа. Все 9 тестов (включая `SecurityAccessTest`) зелёные.
- **Этап 6:** создан веб-интерфейс в стиле **Graphite IT Ops + Light Theme** (`vyze.css`, `fragments/layout.html`, `/tickets`, `/tickets/new`, `/tickets/{id}`, `/cmdb`, `/rules` и соответствующие контроллеры). Сборка и все 9 тестов зелёные.
- **Этап 7:** реализован проактивный мониторинг `MonitoringService` (`@Scheduled`, HTTP/TCP проверка, дедупликация открытых инцидентов), кнопки «Симулировать сбой» / «Восстановить» в `/cmdb`, `MonitoringServiceTest`. Все 10 тестов зелёные.
- **Этап 8:** реализован `TelegramBotService` (отправка через `tg-api.govana.site`, опциональный long-polling, единый `handleCallback`), веб-симулятор `/telegram-sim` и `TelegramBotServiceTest`. Все 11 тестов зелёные.
- **Этап 9:** созданы `AnalyticsController` (`/analytics` и `/api/analytics/summary`), `dashboard.html` с 4 графиками Chart.js (реагируют на переключение темы) и `AnalyticsControllerTest`. Все 13 тестов зелёные.
- **Этап 10:** добавлены multi-stage `Dockerfile` (Temurin 25, non-root, `HEALTHCHECK`), `.dockerignore`, `compose.yaml` (PostgreSQL 16 + `website1_default`), обновлена документация деплоя на `servicedesk.govana.site`.
- **Этап 11:** упрощён интерфейс и ужесточён доступ по ролям (сотруднику — только «Мои заявки», создание заявки и CSAT; инженерам/руководителю убрано создание заявок; закрыт доступ к `/cmdb` и чужим заявкам для `EMPLOYEE`).
- **Этап 12:** добавлен живой HTMX-чат (`ChatMessage`, `ChatMessageRepository`, `TicketChatService`, `fragments/chat.html`, автообновление каждые 3 с после принятия заявки в работу) и новые тесты `RoleIsolationAndChatTest`.
- **Этап 13:** добавлена База знаний (`KnowledgeArticle`, `KnowledgeBaseService`, `KnowledgeBaseController`, 5 стартовых статей, HTMX-подсказки до создания заявки и публикация из решённых тикетов) и тесты `KnowledgeBaseTest` (21/21).
- **Этап 14:** добавлена загрузка скриншотов и файлов (`TicketAttachment`, `AttachmentService`, `AttachmentController`, лимит 5 МБ, белый список типов, превью в заявке и чате, volume `vyze_uploads` в `compose.yaml`) и тесты `AttachmentServiceTest` (23/23).
- **Этап 15:** добавлен глобальный баннер массового сбоя (`activeOutages` в `GlobalModelAdvice`, `fragments/layout.html`, `.major-banner`) и тест `MajorIncidentBannerTest` (24/24).
- **Этап 16:** добавлен живой SLA-контроль (статус `WAITING_USER` с паузой таймера SLA, авто-возобновление при ответе сотрудника в чате со сдвигом дедлайна, фоновый `SlaMonitorService` с алертами риска/просрочки) и тесты `SlaControlTest` (26/26).
- **Этап 17:** добавлены детальная карточка актива CMDB (`/cmdb/{id}` с историей поломок и рекомендацией замены), быстрые шаблоны ответов (Macros) в чате, экспорт отчёта SLA/KPI в CSV (`/analytics/export.csv` с UTF-8 BOM) и тесты `OpsFeaturesTest`.
- **Этап 18:** выполнен полный редизайн UI в стиле **Corbel** нативно в Thymeleaf + CSS + vanilla JS (`vyze-corbel.css`, `vyze-theme.js`): анимированный mesh-фон, плавающий левый/нижний док с поповером стиля, 4 палитры (`Pastel` по умолчанию, `Mono`, `Ocean`, `Sage`) × Светлая/Тёмная темы, капсульная навигация со счётчиком заявок и живым статус-бейджем узлов, цветные KPI-плитки с мини-визуализациями, тёмная Ocean-карточка с анимированным полукруглым SVG-гейджем SLA (31 деление) и живая синхронизация Chart.js. Предыдущий `vyze.css` (Graphite) сохранён без изменений с переключателем `Corbel ↔ Graphite` и Git-тегом `v1-graphite`.
- **Этап 19 (Corbel v2):** добавлены фирменный SVG-favicon (`/images/favicon.svg`), полный док Corbel, реальные уведомления из `TicketEvent`, стек перекрывающихся аватарок команды в шапке, меню профиля, выезжающая боковая панель заявки `<dialog id="cb-ticket-sheet">` с HTMX-подгрузкой `/tickets/{id}/drawer` (5-шаговый Stepper, CMDB/SLA, вкладки `Чат`/`История`/`Действия`, главная кнопка следующего этапа), капсульные табы статусов и поиск на `/tickets`, канбан-доска `/workspace`, раздел `/settings`, а также тепловая карта «Обращения по времени» и интерактивный SVG-пончик «Заявки по категориям» на `/analytics`.
- **Этап 20:** убран переключатель старого дизайна Graphite из интерфейса (оставлен чистый единый стиль Corbel; архив v1 сохранён в Git-теге `v1-graphite`), темой и палитрой по умолчанию сделаны **Mono + Dark** (`vyze-palette-v2` / `vyze-theme-v2`), упрощён левый док (ровно 5 иконок: `Workspace`, `Настройки`, `Help center`, `Уведомления`, `Тема`), улучшен выбор палитры на `/login`, в меню профиля и в `/settings`, выровнены по высоте и единому стилю все 4 демо-карточки входа (включая «Алексей Петров»).

## Принятые архитектурные решения
- Чистый Java-монолит: **Java 25 LTS + Spring Boot 4.2.1 + Thymeleaf + HTMX + Chart.js**.
- База данных: **H2** (in-memory для локальной разработки и тестов) и **PostgreSQL 16** (Docker prod).
- Вход: настоящий **Spring Security** с BCrypt + 4 кнопки быстрого демо-входа на `/login` для удобной проверки.
- Telegram: реальный Bot API через `java.net.http.HttpClient` с поддержкой прокси `https://tg-api.govana.site` + встроенный веб-симулятор `/telegram-sim`.
- UI: стиль **Corbel** по умолчанию (`Light + Pastel`, 4 палитры `Pastel` / `Mono` / `Ocean` / `Sage`, переключение светлой/тёмной темы через View Transitions) + сохранение прошлого **Graphite IT Ops** (`vyze.css`, переключатель в 1 клик, Git-тег `v1-graphite`).
- Целевой поддомен публикации: `https://servicedesk.govana.site`.
