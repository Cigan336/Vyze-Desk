package site.govana.vyzedesk.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.AssetRepository;
import site.govana.vyzedesk.repository.KnowledgeArticleRepository;
import site.govana.vyzedesk.repository.TicketRepository;
import site.govana.vyzedesk.repository.UserAccountRepository;
import site.govana.vyzedesk.service.AttachmentService;
import site.govana.vyzedesk.service.AutoDispatchService;
import site.govana.vyzedesk.service.TelegramBotService;
import site.govana.vyzedesk.service.TicketWorkflowService;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityHardeningTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AssetRepository assetRepo;

    @Autowired
    private UserAccountRepository userRepo;

    @Autowired
    private TicketRepository ticketRepo;

    @Autowired
    private KnowledgeArticleRepository articleRepo;

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private AttachmentService attachmentService;

    @Autowired
    private TicketWorkflowService workflowService;

    @Autowired
    private TelegramBotService telegramBotService;

    @Test
    void cmdbRejectsInternalSsrfMonitorUrls() throws Exception {
        List<String[]> cases = List.of(
                new String[]{"SSRF-LOOP-1", "http://127.0.0.1:8080/health"},
                new String[]{"SSRF-META-1", "http://169.254.169.254/latest/meta-data/"},
                new String[]{"SSRF-DB-1", "tcp://db:5432"},
                new String[]{"SSRF-LAN-1", "http://192.168.0.11:8080"}
        );

        for (String[] c : cases) {
            mockMvc.perform(post("/cmdb/new")
                            .with(user("kuznetsov").roles("ENGINEER_L3"))
                            .with(csrf())
                            .param("inventoryCode", c[0])
                            .param("name", "SSRF Test Asset")
                            .param("assetType", "SERVER")
                            .param("ipAddress", "10.10.9.9")
                            .param("monitoringEnabled", "true")
                            .param("monitorUrl", c[1]))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/cmdb"))
                    .andExpect(flash().attributeExists("error"));

            assertThat(assetRepo.findByInventoryCode(c[0])).isEmpty();
        }
    }

    @Test
    void employeeCannotAccessTeamSettingsAndLoginDoesNotLeakTeam() throws Exception {
        mockMvc.perform(get("/settings").param("tab", "team")
                        .with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/settings")
                        .with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("director@vyze.local"))))
                .andExpect(content().string(not(containsString("kuznetsov@vyze.local"))));

        MvcResult loginResult = mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andReturn();
        Object teamUsers = loginResult.getModelAndView() != null
                ? loginResult.getModelAndView().getModel().get("teamUsers")
                : null;
        if (teamUsers instanceof Collection<?> col) {
            assertThat(col).isEmpty();
        } else {
            assertThat(teamUsers).isNull();
        }
    }

    @Test
    void anonymousAndEmployeeCannotAccessH2Console() throws Exception {
        mockMvc.perform(get("/h2-console/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(get("/h2-console/")
                        .with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isForbidden());
    }

    @Test
    void attachmentRejectsSpoofedPayloadMimeMismatchAndQuota() throws Exception {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Проверка загрузок", "Тест защиты вложений", TicketCategory.SOFTWARE, null);

        MockMultipartFile svgAsPng = new MockMultipartFile(
                "file", "evil.png", "image/png",
                "<svg onload=alert(1)>".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> attachmentService.store(ticket, null, ivanov, svgAsPng))
                .isInstanceOf(IllegalArgumentException.class);

        MockMultipartFile peAsPng = new MockMultipartFile(
                "file", "fake.png", "image/png",
                new byte[]{0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00});
        assertThatThrownBy(() -> attachmentService.store(ticket, null, ivanov, peAsPng))
                .isInstanceOf(IllegalArgumentException.class);

        MockMultipartFile mimeMismatch = new MockMultipartFile(
                "file", "mismatch.png", "text/plain",
                "hello".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> attachmentService.store(ticket, null, ivanov, mimeMismatch))
                .isInstanceOf(IllegalArgumentException.class);

        TicketAttachment first = null;
        for (int i = 1; i <= 10; i++) {
            MockMultipartFile validTxt = new MockMultipartFile(
                    "file", "note-" + i + ".txt", "text/plain",
                    ("line " + i).getBytes(StandardCharsets.UTF_8));
            TicketAttachment saved = attachmentService.store(ticket, null, ivanov, validTxt);
            if (first == null) {
                first = saved;
            }
        }
        MockMultipartFile eleventh = new MockMultipartFile(
                "file", "note-11.txt", "text/plain",
                "overflow".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> attachmentService.store(ticket, null, ivanov, eleventh))
                .isInstanceOf(IllegalArgumentException.class);

        mockMvc.perform(get("/attachments/" + first.getId())
                        .with(user("ivanov").roles("EMPLOYEE")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
    }

    @Test
    void csvExportNeutralizesFormulaInjection() throws Exception {
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();
        petrov.setFullName("=CMD|' /C calc'!A0");
        userRepo.save(petrov);

        String csv = mockMvc.perform(get("/analytics/export.csv")
                        .with(user("director").roles("MANAGER")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(csv).contains("'=CMD");
        assertThat(csv).doesNotContain("\n=CMD");
    }

    @Test
    void nonExistentResourcesReturn404InsteadOf500() throws Exception {
        mockMvc.perform(get("/tickets/999999")
                        .with(user("director").roles("MANAGER")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/cmdb/999999")
                        .with(user("director").roles("MANAGER")))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/kb/999999")
                        .with(user("director").roles("MANAGER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void oversizedInputsAndInvalidUsernameAreRejectedGracefully() throws Exception {
        String longTitle = "A".repeat(250);
        mockMvc.perform(post("/tickets")
                        .with(user("ivanov").roles("EMPLOYEE"))
                        .with(csrf())
                        .param("title", longTitle)
                        .param("description", "Normal description")
                        .param("category", "SOFTWARE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/tickets/new"))
                .andExpect(flash().attributeExists("error"));

        String longName = "N".repeat(200);
        mockMvc.perform(post("/settings/profile")
                        .with(user("ivanov").roles("EMPLOYEE"))
                        .with(csrf())
                        .param("fullName", longName))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/settings?tab=profile"))
                .andExpect(flash().attributeExists("error"));

        mockMvc.perform(post("/settings/team/add")
                        .with(user("director").roles("MANAGER"))
                        .with(csrf())
                        .param("username", "bad user!")
                        .param("fullName", "Bad User")
                        .param("role", "EMPLOYEE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/settings?tab=team"))
                .andExpect(flash().attributeExists("error"));

        assertThat(userRepo.findByUsername("bad user!")).isEmpty();
    }

    @Test
    void closedTicketCannotBeCommentedAndMinutesAreBounded() {
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();
        Ticket closed = ticketRepo.findAll().stream()
                .filter(t -> t.getStatus() == TicketStatus.CLOSED)
                .findFirst().orElseThrow();
        Ticket resolved = ticketRepo.findAll().stream()
                .filter(t -> t.getStatus() == TicketStatus.RESOLVED)
                .findFirst().orElseThrow();
        Ticket open = ticketRepo.findAll().stream()
                .filter(t -> t.getStatus() == TicketStatus.IN_PROGRESS)
                .findFirst().orElseThrow();

        assertThatThrownBy(() -> workflowService.addComment(closed.getId(), petrov, "После закрытия", 10))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> workflowService.resolveTicket(resolved.getId(), petrov, "Повторное решение", 20))
                .isInstanceOf(IllegalStateException.class);

        assertThatThrownBy(() -> workflowService.addComment(open.getId(), petrov, "Слишком много минут", 999999))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void kbHelpfulCannotBeSpammedInSameSession() throws Exception {
        KnowledgeArticle article = articleRepo.findAll().getFirst();
        int before = article.getHelpfulCount();
        MockHttpSession session = new MockHttpSession();

        mockMvc.perform(post("/kb/" + article.getId() + "/helpful")
                        .session(session)
                        .with(user("ivanov").roles("EMPLOYEE"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/kb/" + article.getId() + "/helpful")
                        .session(session)
                        .with(user("ivanov").roles("EMPLOYEE"))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        int after = articleRepo.findById(article.getId()).orElseThrow().getHelpfulCount();
        assertThat(after).isEqualTo(before + 1);
    }

    @Test
    void telegramPollingIgnoresUnauthorizedChatIdAndMapsAuthorizedEngineer() throws Exception {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();
        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Проверка Telegram", "Проверка проверки chat_id", TicketCategory.SOFTWARE, null);

        TelegramBotService target = AopTestUtils.getTargetObject(telegramBotService);
        Method processUpdates = TelegramBotService.class.getDeclaredMethod("processUpdatesJson", String.class);
        processUpdates.setAccessible(true);

        String unauthorizedJson = """
                {"ok":true,"result":[{"update_id":101,"callback_query":{"id":"cb-unauth","from":{"id":999999999},"message":{"chat":{"id":999999999}},"data":"take:%d"}}]}
                """.formatted(ticket.getId());
        processUpdates.invoke(target, unauthorizedJson);

        Ticket afterUnauth = ticketRepo.findById(ticket.getId()).orElseThrow();
        assertThat(afterUnauth.getStatus()).isEqualTo(TicketStatus.NEW);

        String authorizedJson = """
                {"ok":true,"result":[{"update_id":102,"callback_query":{"id":"cb-auth","from":{"id":"%s"},"message":{"chat":{"id":"%s"}},"data":"take:%d"}}]}
                """.formatted(petrov.getTelegramChatId(), petrov.getTelegramChatId(), ticket.getId());
        processUpdates.invoke(target, authorizedJson);

        Ticket afterAuth = ticketRepo.findById(ticket.getId()).orElseThrow();
        assertThat(afterAuth.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
        assertThat(afterAuth.getAssignee().getUsername()).isEqualTo("petrov");
    }

    @Test
    void securityHeadersAndSideSheetCleanupArePresent() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

        String js = Files.readString(Path.of("src/main/resources/static/js/vyze-theme.js"), StandardCharsets.UTF_8);
        assertThat(js).contains("addEventListener('close'");
        assertThat(js).contains("cb-ticket-sheet-content");
    }
}
