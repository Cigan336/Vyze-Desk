package site.govana.vyzedesk.web;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;
import site.govana.vyzedesk.domain.UserAccount;
import site.govana.vyzedesk.repository.UserAccountRepository;
import site.govana.vyzedesk.service.AttachmentService;

import java.nio.charset.StandardCharsets;
import java.security.Principal;

@Controller
public class AttachmentController {

    private final AttachmentService attachmentService;
    private final UserAccountRepository userRepo;

    public AttachmentController(AttachmentService attachmentService, UserAccountRepository userRepo) {
        this.attachmentService = attachmentService;
        this.userRepo = userRepo;
    }

    @GetMapping("/attachments/{id}")
    public ResponseEntity<Resource> download(@PathVariable Long id, Principal principal) {
        UserAccount viewer = principal != null
                ? userRepo.findByUsername(principal.getName()).orElse(null)
                : null;
        AttachmentService.LoadedAttachment loaded;
        try {
            loaded = attachmentService.loadAsResource(id, viewer);
        } catch (AccessDeniedException ex) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, ex.getMessage());
        }
        ContentDisposition disposition = (loaded.meta().isImage()
                ? ContentDisposition.inline()
                : ContentDisposition.attachment())
                .filename(loaded.meta().getOriginalFilename(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(loaded.meta().getContentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(loaded.resource());
    }
}
