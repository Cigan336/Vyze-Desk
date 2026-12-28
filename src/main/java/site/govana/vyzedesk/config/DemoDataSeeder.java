package site.govana.vyzedesk.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.*;

import java.time.LocalDateTime;

@Component
public class DemoDataSeeder implements ApplicationRunner {

    private final UserAccountRepository userRepo;
    private final AssetRepository assetRepo;
    private final RoutingRuleRepository ruleRepo;
    private final TicketRepository ticketRepo;
    private final TicketEventRepository eventRepo;
    private final TelegramNotificationRepository telegramRepo;
    private final ChatMessageRepository chatRepo;
    private final KnowledgeArticleRepository articleRepo;
    private final PasswordEncoder passwordEncoder;

    public DemoDataSeeder(UserAccountRepository userRepo,
                          AssetRepository assetRepo,
                          RoutingRuleRepository ruleRepo,
                          TicketRepository ticketRepo,
                          TicketEventRepository eventRepo,
                          TelegramNotificationRepository telegramRepo,
                          ChatMessageRepository chatRepo,
                          KnowledgeArticleRepository articleRepo,
                          PasswordEncoder passwordEncoder) {
        this.userRepo = userRepo;
        this.assetRepo = assetRepo;
        this.ruleRepo = ruleRepo;
        this.ticketRepo = ticketRepo;
        this.eventRepo = eventRepo;
        this.telegramRepo = telegramRepo;
        this.chatRepo = chatRepo;
        this.articleRepo = articleRepo;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepo.count() == 0) {
            seedCoreData();
        }
        if (articleRepo.count() == 0) {
            seedKnowledgeArticles();
        }
    }

    private void seedCoreData() {

        String hash = passwordEncoder.encode("demo123");

        UserAccount ivanov = userRepo.save(new UserAccount(
                "ivanov", hash, "Иван Иванов", "Бухгалтерия",
                Role.EMPLOYEE, null, null));
        UserAccount smirnova = userRepo.save(new UserAccount(
                "smirnova", hash, "Анна Смирнова", "Отдел продаж",
                Role.EMPLOYEE, null, null));
        UserAccount petrov = userRepo.save(new UserAccount(
                "petrov", hash, "Алексей Петров", "ИТ-поддержка L2",
                Role.ENGINEER_L2, Specialization.WORKSTATIONS, "demo-chat-petrov"));
        UserAccount sidorov = userRepo.save(new UserAccount(
                "sidorov", hash, "Дмитрий Сидоров", "Сетевая группа L2",
                Role.ENGINEER_L2, Specialization.NETWORK, "demo-chat-sidorov"));
        UserAccount kuznetsov = userRepo.save(new UserAccount(
                "kuznetsov", hash, "Сергей Кузнецов", "Инфраструктура L3",
                Role.ENGINEER_L3, Specialization.SERVERS, "demo-chat-kuznetsov"));
        userRepo.save(new UserAccount(
                "director", hash, "Елена Волкова", "ИТ-дирекция",
                Role.MANAGER, null, "demo-chat-director"));

        // CMDB активы
        Asset pcIvanov = assetRepo.save(new Asset(
                "PC-ACC-014", "Рабочая станция бухгалтерии №14", AssetType.PC,
                "10.10.2.14", "Intel Core i5-12400", 16, "Windows 11 Pro",
                "Кабинет 204", ivanov, AssetStatus.UP, false, null));
        Asset ltSmirnova = assetRepo.save(new Asset(
                "LT-SLS-027", "Ноутбук отдела продаж №27", AssetType.LAPTOP,
                "10.10.3.27", "AMD Ryzen 5 7530U", 16, "Windows 11 Pro",
                "Офис 312", smirnova, AssetStatus.UP, false, null));
        Asset prtAcc = assetRepo.save(new Asset(
                "PRT-ACC-002", "МФУ HP LaserJet Pro 428", AssetType.PRINTER,
                "10.10.2.202", "Embedded 1.2 GHz", 1, "HP Firmware",
                "Коридор 2 этаж", null, AssetStatus.UP, false, null));
        Asset srvErp = assetRepo.save(new Asset(
                "SRV-ERP-01", "Сервер 1С / ERP Основной", AssetType.SERVER,
                "10.10.10.11", "Intel Xeon Silver 4314 (16c)", 128, "Ubuntu 24.04 LTS",
                "Серверная стойка A1", null, AssetStatus.UP, true, null));
        Asset srvDb = assetRepo.save(new Asset(
                "SRV-DB-02", "Кластер PostgreSQL (Master)", AssetType.SERVER,
                "10.10.10.12", "AMD EPYC 7313P (16c)", 256, "Ubuntu 24.04 LTS",
                "Серверная стойка A2", null, AssetStatus.UP, true, null));
        Asset srvMail = assetRepo.save(new Asset(
                "SRV-MAIL-03", "Корпоративный почтовый сервер", AssetType.SERVER,
                "10.10.10.15", "Intel Xeon E-2388G", 64, "Debian 12",
                "Серверная стойка B1", null, AssetStatus.UP, true, null));
        Asset swCore = assetRepo.save(new Asset(
                "SW-CORE-01", "Коммутатор ядра Cisco Catalyst", AssetType.NETWORK_NODE,
                "10.10.0.1", "ASIC 128 Gbps", 8, "IOS XE 17.9",
                "Серверная стойка N1", null, AssetStatus.UP, true, null));
        Asset gwOffice = assetRepo.save(new Asset(
                "GW-OFFICE-01", "Шлюз офисной сети MikroTik CCR", AssetType.NETWORK_NODE,
                "10.10.0.254", "ARM64 16-Core", 16, "RouterOS 7.16",
                "Серверная стойка N1", null, AssetStatus.UP, true, null));

        // Правила авто-диспетчеризации
        ruleRepo.save(new RoutingRule(TicketCategory.HARDWARE, LineLevel.L2, Specialization.WORKSTATIONS, 4, TicketPriority.MEDIUM));
        ruleRepo.save(new RoutingRule(TicketCategory.SOFTWARE, LineLevel.L2, Specialization.WORKSTATIONS, 8, TicketPriority.LOW));
        ruleRepo.save(new RoutingRule(TicketCategory.ACCESS, LineLevel.L2, Specialization.WORKSTATIONS, 4, TicketPriority.MEDIUM));
        ruleRepo.save(new RoutingRule(TicketCategory.NETWORK, LineLevel.L2, Specialization.NETWORK, 2, TicketPriority.HIGH));
        ruleRepo.save(new RoutingRule(TicketCategory.SERVER_INCIDENT, LineLevel.L3, Specialization.SERVERS, 1, TicketPriority.CRITICAL));

        LocalDateTime now = LocalDateTime.now();

        // Исторические закрытые заявки (для честного дашборда SLA/KPI)
        seedClosed(1, "Замена термопасты и чистка ПК", "Сильный шум кулера и нагрев при работе с отчётами.",
                TicketCategory.HARDWARE, TicketPriority.MEDIUM, LineLevel.L2, TicketSource.USER,
                ivanov, petrov, pcIvanov, now.minusDays(12), 4, 95, 5, "Очень быстро и аккуратно, спасибо!");
        seedClosed(2, "Обрыв VPN каждые 15 минут", "При работе из дома сбрасывается туннель.",
                TicketCategory.NETWORK, TicketPriority.HIGH, LineLevel.L2, TicketSource.USER,
                smirnova, sidorov, ltSmirnova, now.minusDays(11), 2, 70, 5, "Проблему устранили в тот же час.");
        seedClosed(3, "Не печатает сетевой принтер бухгалтерии", "Задания зависают в очереди.",
                TicketCategory.HARDWARE, TicketPriority.MEDIUM, LineLevel.L2, TicketSource.USER,
                ivanov, petrov, prtAcc, now.minusDays(10), 4, 150, 4, "Перезапустили спулер и обновили драйвер.");
        seedClosed(4, "Высокая загрузка CPU на SRV-ERP-01", "Проактивный алерт по росту отклика 1С.",
                TicketCategory.SERVER_INCIDENT, TicketPriority.CRITICAL, LineLevel.L3, TicketSource.PROACTIVE_MONITORING,
                null, kuznetsov, srvErp, now.minusDays(9), 1, 45, 5, "Оптимизированы зависшие сеансы.");
        seedClosed(5, "Повторное замятие бумаги в лотке 2", "После 10 листов срабатывает ошибка датчика.",
                TicketCategory.HARDWARE, TicketPriority.MEDIUM, LineLevel.L2, TicketSource.USER,
                ivanov, petrov, prtAcc, now.minusDays(8), 4, 310, 3, "Починили, но пришлось долго ждать ролик."); // просрочена SLA
        seedClosed(6, "Настройка доступа к папке договоров", "Нет прав на чтение архива Q3.",
                TicketCategory.ACCESS, TicketPriority.MEDIUM, LineLevel.L2, TicketSource.USER,
                smirnova, petrov, ltSmirnova, now.minusDays(7), 4, 40, 5, "Доступ выдали за 40 минут.");
        seedClosed(7, "Потеря пакетов на шлюзе GW-OFFICE-01", "Кратковременные просадки до 8% потерь.",
                TicketCategory.NETWORK, TicketPriority.HIGH, LineLevel.L3, TicketSource.PROACTIVE_MONITORING,
                null, kuznetsov, gwOffice, now.minusDays(6), 2, 165, 4, "Заменили патч-корд и перепрошили порт."); // просрочена SLA
        seedClosed(8, "Установка обновления браузера и плагина ЭЦП", "Не проходит подпись в клиент-банке.",
                TicketCategory.SOFTWARE, TicketPriority.LOW, LineLevel.L2, TicketSource.USER,
                ivanov, petrov, pcIvanov, now.minusDays(5), 8, 55, 5, "Всё заработало.");
        seedClosed(9, "Задержка доставки исходящей почты", "Очередь сообщений на SRV-MAIL-03 выросла до 120.",
                TicketCategory.SERVER_INCIDENT, TicketPriority.CRITICAL, LineLevel.L3, TicketSource.PROACTIVE_MONITORING,
                null, kuznetsov, srvMail, now.minusDays(4), 1, 50, 5, "Сняли блокировку на релее.");

        // 2 решённых заявки, ожидающих оценку CSAT
        Ticket t10 = createTicket(10, "Замена сетевого кабеля на рабочем месте",
                "Нестабильный линк 100 Мбит/с вместо 1 Гбит/с.",
                TicketCategory.NETWORK, TicketPriority.HIGH, TicketStatus.RESOLVED, LineLevel.L2, TicketSource.USER,
                smirnova, sidorov, ltSmirnova, now.minusDays(2), now.minusDays(2).plusHours(2));
        t10.setResolvedAt(now.minusDays(2).plusMinutes(65));
        t10.setTimeSpentMinutes(40);
        ticketRepo.save(t10);
        eventRepo.save(new TicketEvent(t10, null, TicketEventType.AUTO_DISPATCHED,
                "Прикреплён актив " + ltSmirnova.getHardwareSummary() + ". Назначен Дмитрий Сидоров (L2).", t10.getCreatedAt()));
        eventRepo.save(new TicketEvent(t10, sidorov, TicketEventType.RESOLVED,
                "Заменён патч-корд, линк восстановлен на 1 Гбит/с.", t10.getResolvedAt()));

        Ticket t11 = createTicket(11, "Сбой синхронизации 1С на ПК бухгалтерии",
                "При закрытии месяца выскакивает ошибка доступа к базе.",
                TicketCategory.SOFTWARE, TicketPriority.LOW, TicketStatus.RESOLVED, LineLevel.L2, TicketSource.USER,
                ivanov, petrov, pcIvanov, now.minusDays(1), now.minusDays(1).plusHours(8));
        t11.setResolvedAt(now.minusDays(1).plusMinutes(95));
        t11.setTimeSpentMinutes(55);
        ticketRepo.save(t11);
        eventRepo.save(new TicketEvent(t11, null, TicketEventType.AUTO_DISPATCHED,
                "Прикреплён актив " + pcIvanov.getHardwareSummary() + ". Назначен Алексей Петров (L2).", t11.getCreatedAt()));
        eventRepo.save(new TicketEvent(t11, petrov, TicketEventType.RESOLVED,
                "Очищен локальный кэш 1С и обновлены права каталога.", t11.getResolvedAt()));

        // Активные заявки в работе и эскалации
        Ticket t12 = createTicket(12, "Периодически гаснет второй монитор",
                "Во время видеозвонков экран темнеет на 2–3 секунды.",
                TicketCategory.HARDWARE, TicketPriority.MEDIUM, TicketStatus.IN_PROGRESS, LineLevel.L2, TicketSource.USER,
                ivanov, petrov, pcIvanov, now.minusHours(2), now.plusHours(2));
        t12.setTimeSpentMinutes(20);
        ticketRepo.save(t12);
        eventRepo.save(new TicketEvent(t12, ivanov, TicketEventType.CREATED, "Заявка создана пользователем.", t12.getCreatedAt()));
        eventRepo.save(new TicketEvent(t12, null, TicketEventType.AUTO_DISPATCHED,
                "Контекст CMDB: " + pcIvanov.getHardwareSummary() + ". Назначен Алексей Петров (L2).", t12.getCreatedAt().plusSeconds(5)));
        eventRepo.save(new TicketEvent(t12, petrov, TicketEventType.ASSIGNED, "Взята в работу, проверяю кабель DisplayPort.", t12.getCreatedAt().plusMinutes(12)));

        Ticket t13 = createTicket(13, "Недоступна тестовая подсеть VLAN 40",
                "Не проходят пинги до стендовых адресов из отдела продаж.",
                TicketCategory.NETWORK, TicketPriority.HIGH, TicketStatus.ESCALATED, LineLevel.L3, TicketSource.USER,
                smirnova, kuznetsov, swCore, now.minusMinutes(90), now.plusMinutes(30));
        t13.setTimeSpentMinutes(35);
        ticketRepo.save(t13);
        eventRepo.save(new TicketEvent(t13, smirnova, TicketEventType.CREATED, "Заявка создана пользователем.", t13.getCreatedAt()));
        eventRepo.save(new TicketEvent(t13, null, TicketEventType.AUTO_DISPATCHED,
                "Назначен Дмитрий Сидоров (L2).", t13.getCreatedAt().plusSeconds(5)));
        eventRepo.save(new TicketEvent(t13, sidorov, TicketEventType.ESCALATED,
                "Требуется проверка ACL на коммутаторе ядра SW-CORE-01 — эскалировано на L3 (Сергей Кузнецов).", now.minusMinutes(35)));

        Ticket t14 = createTicket(14, "Медленная выборка резервных копий на SRV-DB-02",
                "Ночной бэкап длится на 40% дольше обычного.",
                TicketCategory.SERVER_INCIDENT, TicketPriority.HIGH, TicketStatus.NEW, LineLevel.L3, TicketSource.PROACTIVE_MONITORING,
                null, kuznetsov, srvDb, now.minusMinutes(25), now.plusMinutes(35));
        ticketRepo.save(t14);
        eventRepo.save(new TicketEvent(t14, null, TicketEventType.PROACTIVE_ALERT,
                "Проактивный контроль зафиксировал деградацию I/O на " + srvDb.getHardwareSummary() + ".", t14.getCreatedAt()));

        // Начальная переписка в чате по активной заявке t12
        chatRepo.save(new ChatMessage(t12, petrov,
                "Добрый день, Иван! Взял вашу заявку в работу. Подскажите, гаснет только правый монитор или оба?",
                t12.getCreatedAt().plusMinutes(14)));
        chatRepo.save(new ChatMessage(t12, ivanov,
                "Здравствуйте! Гаснет только правый, который подключён через переходник DisplayPort.",
                t12.getCreatedAt().plusMinutes(18)));
        chatRepo.save(new ChatMessage(t12, petrov,
                "Понял, захвачу запасной кабель DP и подойду в кабинет 204 через 10 минут.",
                t12.getCreatedAt().plusMinutes(21)));

        // Начальные уведомления в веб-симуляторе Telegram
        telegramRepo.save(new TelegramNotification(t12, petrov, petrov.getTelegramChatId(),
                "[VYZE-0012] Новая заявка (L2 · Средний)\nТема: Периодически гаснет второй монитор\nПК: " + pcIvanov.getHardwareSummary(),
                false, t12.getCreatedAt().plusSeconds(8)));
        telegramRepo.save(new TelegramNotification(t13, kuznetsov, kuznetsov.getTelegramChatId(),
                "[VYZE-0013] Эскалация на L3 (Высокий)\nТема: Недоступна тестовая подсеть VLAN 40\nУзел: " + swCore.getHardwareSummary() + "\nПричина: Требуется проверка ACL на коммутаторе ядра.",
                false, now.minusMinutes(35)));
        telegramRepo.save(new TelegramNotification(t14, kuznetsov, kuznetsov.getTelegramChatId(),
                "[VYZE-0014] ПРОАКТИВНЫЙ АЛЕРТ (L3 · Высокий)\nУзел: " + srvDb.getHardwareSummary() + "\nМедленная выборка резервных копий.",
                false, t14.getCreatedAt().plusSeconds(3)));
    }

    private void seedKnowledgeArticles() {
        UserAccount petrov = userRepo.findByUsername("petrov").orElse(null);
        UserAccount sidorov = userRepo.findByUsername("sidorov").orElse(null);
        LocalDateTime now = LocalDateTime.now();

        articleRepo.save(new KnowledgeArticle(
                "Как подключиться к корпоративному VPN или устранить обрыв",
                TicketCategory.NETWORK,
                "1. Откройте клиент VPN в трее возле часов и нажмите «Отключить».\n2. Подождите 10 секунд и проверьте, что домашний Wi-Fi работает.\n3. Нажмите «Подключить» снова — при ошибке сертификата перезагрузите ПК.\n4. Если обрывы повторяются каждые 15 минут, создайте заявку с приложенным скриншотом ошибки.",
                "vpn впн обрыв туннель сеть удаленка",
                sidorov, 18, now.minusDays(20)));
        articleRepo.save(new KnowledgeArticle(
                "Очистка кэша 1С при ошибке синхронизации",
                TicketCategory.SOFTWARE,
                "1. Полностью закройте все окна 1С:Предприятие.\n2. Нажмите Win+R, введите %LOCALAPPDATA%\\1C\\1cv8 и нажмите Enter.\n3. Удалите папки с длинными буквенно-цифровыми именами (временный кэш).\n4. Запустите 1С повторно — база подтянет свежие метаданные.",
                "1с 1c кэш ошибка синхронизация бухгалтерия",
                petrov, 24, now.minusDays(18)));
        articleRepo.save(new KnowledgeArticle(
                "Не печатает сетевой принтер: быстрая проверка",
                TicketCategory.HARDWARE,
                "1. Проверьте, горит ли зелёный индикатор готовности на панели МФУ и есть ли бумага в лотке.\n2. Откройте «Очередь печати» и удалите зависшие документы.\n3. Попробуйте отправить тестовую страницу.\n4. Если ошибка не исчезла — укажите номер лотка и создайте заявку.",
                "принтер мфу печать замятие бумага очередь",
                petrov, 12, now.minusDays(14)));
        articleRepo.save(new KnowledgeArticle(
                "Ошибка подписи ЭЦП в браузере и клиент-банке",
                TicketCategory.SOFTWARE,
                "1. Убедитесь, что токен (Rutoken/JaCarta) плотно вставлен в USB-порт на задней панели ПК.\n2. Перезапустите браузер после обновления.\n3. Проверьте, что включено расширение плагина КриптоПро ЭЦП Browser plug-in.\n4. При истечении срока действия сертификата обратитесь в поддержку.",
                "эцп криптопро подпись клиент-банк браузер сертификат",
                petrov, 15, now.minusDays(10)));
        articleRepo.save(new KnowledgeArticle(
                "Гаснет или не определяется второй монитор",
                TicketCategory.HARDWARE,
                "1. Проверьте плотность подключения кабеля HDMI или DisplayPort с обеих сторон.\n2. Нажмите Win+P и выберите режим «Расширить».\n3. Попробуйте подключить кабель без переходника напрямую в видеокарту.\n4. Если экран продолжает мигать, создайте заявку — принесём запасной кабель.",
                "монитор экран displayport hdmi гаснет мигает",
                petrov, 9, now.minusDays(6)));
    }

    private void seedClosed(int num, String title, String desc, TicketCategory category,
                            TicketPriority priority, LineLevel line, TicketSource source,
                            UserAccount requester, UserAccount assignee, Asset asset,
                            LocalDateTime createdAt, int slaHours, int minutesToResolve,
                            int csat, String csatComment) {
        Ticket t = createTicket(num, title, desc, category, priority, TicketStatus.CLOSED,
                line, source, requester, assignee, asset, createdAt, createdAt.plusHours(slaHours));
        t.setResolvedAt(createdAt.plusMinutes(minutesToResolve));
        t.setClosedAt(createdAt.plusMinutes(minutesToResolve + 20));
        t.setTimeSpentMinutes(Math.max(15, minutesToResolve - 10));
        t.setCsatRating(csat);
        t.setCsatComment(csatComment);
        ticketRepo.save(t);
        eventRepo.save(new TicketEvent(t, requester,
                source == TicketSource.PROACTIVE_MONITORING ? TicketEventType.PROACTIVE_ALERT : TicketEventType.CREATED,
                source == TicketSource.PROACTIVE_MONITORING ? "Автоматический инцидент мониторинга." : "Заявка создана пользователем.",
                createdAt));
        eventRepo.save(new TicketEvent(t, assignee, TicketEventType.RESOLVED, "Проблема устранена.", t.getResolvedAt()));
        eventRepo.save(new TicketEvent(t, requester, TicketEventType.CLOSED, "Оценка CSAT: " + csat + "/5. " + csatComment, t.getClosedAt()));
    }

    private Ticket createTicket(int num, String title, String desc, TicketCategory category,
                                TicketPriority priority, TicketStatus status, LineLevel line,
                                TicketSource source, UserAccount requester, UserAccount assignee,
                                Asset asset, LocalDateTime createdAt, LocalDateTime slaDeadline) {
        String number = String.format("VYZE-%04d", num);
        return new Ticket(number, title, desc, category, priority, status, line, source,
                requester, assignee, asset, slaDeadline, createdAt);
    }
}
