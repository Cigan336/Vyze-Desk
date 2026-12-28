package site.govana.vyzedesk.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.UserAccountRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AttachmentServiceTest {

    @Autowired
    private AttachmentService attachmentService;

    @Autowired
    private AutoDispatchService autoDispatchService;

    @Autowired
    private TicketWorkflowService workflowService;

    @Autowired
    private TicketChatService chatService;

    @Autowired
    private UserAccountRepository userRepo;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void storesImageInTicketAndChatAndRejectsExecutable() {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        UserAccount petrov = userRepo.findByUsername("petrov").orElseThrow();
        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Ошибка на экране", "Прикрепляю скриншот", TicketCategory.SOFTWARE, null);

        MockMultipartFile png = new MockMultipartFile(
                "file", "screenshot.png", "image/png", new byte[]{1, 2, 3, 4});
        TicketAttachment ticketAtt = attachmentService.store(ticket, null, ivanov, png);
        assertThat(ticketAtt).isNotNull();
        assertThat(ticketAtt.isImage()).isTrue();
        assertThat(attachmentService.getTicketOnlyAttachments(ticket)).hasSize(1);

        workflowService.takeInProgress(ticket.getId(), petrov);
        ChatMessage msg = chatService.sendMessage(ticket.getId(), ivanov, "Вот ещё один скрин");
        TicketAttachment chatAtt = attachmentService.store(ticket, msg, ivanov, png);
        assertThat(attachmentService.getChatAttachmentsMap(ticket).get(msg.getId())).containsExactly(chatAtt);

        MockMultipartFile exe = new MockMultipartFile(
                "file", "virus.exe", "application/octet-stream", new byte[]{1, 2});
        assertThatThrownBy(() -> attachmentService.store(ticket, null, ivanov, exe))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Недопустимый формат");
    }

    @Test
    @WithMockUser(username = "smirnova", roles = {"EMPLOYEE"})
    void otherEmployeeCannotDownloadPrivateAttachment() throws Exception {
        UserAccount ivanov = userRepo.findByUsername("ivanov").orElseThrow();
        Ticket ticket = autoDispatchService.createUserTicket(
                ivanov, "Личный скриншот", "Для бухгалтерии", TicketCategory.ACCESS, null);
        MockMultipartFile txt = new MockMultipartFile(
                "file", "log.txt", "text/plain", "secret log".getBytes());
        TicketAttachment att = attachmentService.store(ticket, null, ivanov, txt);

        assertThatThrownBy(() -> attachmentService.loadAsResource(att.getId(),
                userRepo.findByUsername("smirnova").orElseThrow()))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
        // Через HTTP для не-автора также не отдаём файл
        int code = mockMvc.perform(get("/attachments/" + att.getId())).andReturn().getResponse().getStatus();
        assertThat(code).isIn(403, 500);
    }
}
