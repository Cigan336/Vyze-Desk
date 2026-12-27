# Правила проекта Vyze Desk

## Стек и среда
- Язык: **Java 25 LTS** (OpenJDK Temurin).
- Фреймворк: **Spring Boot 4.2.1**, сборка через Maven Wrapper (`.\mvnw.cmd`).
- Веб-слой: **Spring MVC + Thymeleaf + HTMX + Chart.js** (чистый Java-монолит без Node.js).
- БД: **H2** (профиль `dev` и тесты), **PostgreSQL 16** (профиль `prod` / Docker).
- Безопасность: **Spring Security** (BCrypt, 4 роли: `EMPLOYEE`, `ENGINEER_L2`, `ENGINEER_L3`, `MANAGER`).

## Основные команды
- Запуск всех тестов: `.\mvnw.cmd test`
- Локальный запуск: `.\mvnw.cmd spring-boot:run`
- Сборка JAR: `.\mvnw.cmd package -DskipTests`

## Ограничения
- Тесты без моего разрешения не менять и не удалять.
- Не коммитить секреты, токены, пароли и `.env` (использовать `.env.example`).
- Не делать `git push` без явного подтверждения пользователя.
- Перед каждым этапом/крупной правкой фиксировать рабочее состояние понятным коммитом в Git.
- Источники правды проекта: `SPEC.md`, `PLAN.md`, `PROGRESS.md`.
