# План реализации Vyze Desk (10 этапов / 10 коммитов)

| № | Этап | Статус | Критерий готовности |
|---|---|---|---|
| 1 | Документация, Git, `.env.example`, анализ конкурентов | 🔄 В работе | Созданы `SPEC.md`, `PLAN.md`, `PROGRESS.md`, `AGENTS.md`, `README.md`, коммит 1 |
| 2 | Каркас Spring Boot 4.2.1 (Java 25 + Maven Wrapper) | ⏳ Ожидает | `.\mvnw.cmd test` проходит на H2 и готов профиль PostgreSQL |
| 3 | Модель данных CMDB/Service Desk и демо-данные | ⏳ Ожидает | 6 JPA-сущностей, репозитории, `DemoDataSeeder` (14+ тикетов, 8 активов) |
| 4 | Ядро бизнес-логики + JUnit 5 тесты (TDD) | ⏳ Ожидает | `AutoDispatchService`, `TicketWorkflowService`, `AnalyticsService`, зелёные тесты |
| 5 | Spring Security, роли и 1-click демо-вход | ⏳ Ожидает | `/login` с 4 демо-кнопками, тесты прав доступа `MockMvc` |
| 6 | Веб-интерфейс Thymeleaf + HTMX (Graphite/Light) | ⏳ Ожидает | `/tickets`, `/tickets/new`, `/tickets/{id}`, `/cmdb`, `/rules`, переключатель темы |
| 7 | Проактивный мониторинг и симуляция сбоев | ⏳ Ожидает | `@Scheduled` опрос, дедупликация тикетов, кнопки в CMDB, тесты |
| 8 | Telegram Bot API + веб-симулятор | ⏳ Ожидает | Отправка карточек через `tg-api.govana.site`, обработка callback, `/telegram-sim`, тесты |
| 9 | CSAT-оценка и дашборд SLA/KPI (Chart.js) | ⏳ Ожидает | Форма CSAT в карточке тикета, `/analytics` с 4 графиками, `/api/analytics/summary`, тесты |
| 10 | Docker-стек и подготовка к `servicedesk.govana.site` | ⏳ Ожидает | Multi-stage `Dockerfile`, `compose.yaml`, `mvnw package`, финальная проверка в браузере |
