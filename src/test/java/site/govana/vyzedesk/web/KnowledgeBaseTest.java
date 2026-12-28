package site.govana.vyzedesk.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.KnowledgeArticle;
import site.govana.vyzedesk.domain.Ticket;
import site.govana.vyzedesk.domain.TicketCategory;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.UserAccountRepository;
import site.govana.vyzedesk.service.AutoDispatchService;
import site.govana.vyzedesk.service.KnowledgeBaseService;
import site.govana.vyzedesk.service.TicketWorkflowService;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class KnowledgeBaseTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private KnowledgeBaseService kbService;

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private TicketWorkflowService workflowService;

    @Autowired
    private UserAccountRepository userRepo;

    @Test
    @WithMockUser(username = "ivanov", roles = {"EMPLOYEE"})
    void suggestsArticlesForTicketTitleAndMarksHelpful() throws Exception {
        List<KnowledgeArticle> suggestions = kbService.suggestForTicket("обрыв VPN", TicketCategory.NETWORK);
        assertThat(suggestions).isNotEmpty();
        KnowledgeArticle vpn = suggestions.getFirst();
        int before = vpn.getHelpfulCount();

        kbService.markHelpful(vpn.getId());
        assertThat(kbService.getById(vpn.getId()).getHelpfulCount()).isEqualTo(before + 1);

        mockMvc.perform(get("/kb/suggest").param("title", "VPN").param("category", "NETWORK"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("VPN")));
    }

    @Test
    @WithMockUser(username = "ivanov", roles = {"EMPLOYEE"})
    void employeeCannotPublishKnowledgeArticle() throws Exception {
        mockMvc.perform(post("/kb").with(csrf())
                        .param("title", "Тест")
                        .param("category", "SOFTWARE")
                        .param("content", "Текст"))
                .andExpect(status().isForbidden());
    }

    @Test
    void engineerCanPublishArticleFromResolvedTicket() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();

        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Ошибка драйвера МФУ", "Не сканирует по сети", TicketCategory.HARDWARE, null);
        workflowService.resolveTicket(ticket.getId(), petrov, "Обновили драйвер WIA.", 20);

        KnowledgeArticle article = kbService.createFromTicket(ticket.getId(), petrov);
        assertThat(article.getTitle()).isEqualTo("Ошибка драйвера МФУ");
        assertThat(article.getContent()).contains("Обновили драйвер WIA.");
    }
}
