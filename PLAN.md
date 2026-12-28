# План реализации Vyze Desk (10 этапов / 10 коммитов)

| № | Этап | Статус | Критерий готовности |
|---|---|---|---|
| 1 | Документация, Git, `.env.example`, анализ конкурентов | ✅ Готово | Созданы `SPEC.md`, `PLAN.md`, `PROGRESS.md`, `AGENTS.md`, `README.md`, коммит 1 |
| 2 | Каркас Spring Boot 4.2.1 (Java 25 + Maven Wrapper) | ✅ Готово | `.\mvnw.cmd test` проходит на H2 и готов профиль PostgreSQL |
| 3 | Модель данных CMDB/Service Desk и демо-данные | ✅ Готово | 6 JPA-сущностей, репозитории, `DemoDataSeeder` (14+ тикетов, 8 активов) |
| 4 | Ядро бизнес-логики + JUnit 5 тесты (TDD) | ✅ Готово | `AutoDispatchService`, `TicketWorkflowService`, `AnalyticsService`, зелёные тесты |
| 5 | Spring Security, роли и 1-click демо-вход | ✅ Готово | `/login` с 4 демо-кнопками, тесты прав доступа `MockMvc` |
| 6 | Веб-интерфейс Thymeleaf + HTMX (Graphite/Light) | ✅ Готово | `/tickets`, `/tickets/new`, `/tickets/{id}`, `/cmdb`, `/rules`, переключатель темы |
| 7 | Проактивный мониторинг и симуляция сбоев | ✅ Готово | `@Scheduled` опрос, дедупликация тикетов, кнопки в CMDB, тесты |
| 8 | Telegram Bot API + веб-симулятор | ✅ Готово | Отправка карточек через `tg-api.govana.site`, обработка callback, `/telegram-sim`, тесты |
| 9 | CSAT-оценка и дашборд SLA/KPI (Chart.js) | ✅ Готово | Форма CSAT в карточке тикета, `/analytics` с 4 графиками, `/api/analytics/summary`, тесты |
| 10 | Docker-стек и подготовка к `servicedesk.govana.site` | ✅ Готово | Multi-stage `Dockerfile`, `compose.yaml`, `mvnw package`, финальная проверка в браузере |
| 11 | Упрощение UX и изоляция прав по ролям | ✅ Готово | Минимальный кабинет сотрудника, закрыты `/cmdb` и чужие тикеты |
| 12 | Живой HTMX-чат между автором и специалистом | ✅ Готово | `ChatMessage`, `TicketChatService`, автообновление 3 с, тесты |
| 13 | База знаний (Self-Service) + HTMX-подсказки | ✅ Готово | `/kb`, `/kb/suggest`, публикация из тикета, тесты |
| 14 | Скриншоты и вложения в заявки и чат | ✅ Готово | Лимит 5 МБ, белый список типов, превью, `/attachments/{id}`, тесты |
| 15 | Баннер массового сбоя (Major Incident) | ✅ Готово | Авто-баннер в шапке при `DOWN` узла CMDB, тесты |
| 16 | Пауза SLA (`WAITING_USER`) и алерты риска | ✅ Готово | Авто-возобновление при ответе в чате, `SlaMonitorService`, тесты |
| 17 | Карточка актива `/cmdb/{id}`, шаблоны ответов, CSV | ✅ Готово | История поломок, Macros в чате, `/analytics/export.csv`, тесты |
