package site.govana.vyzedesk.service;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import site.govana.vyzedesk.config.VyzeProperties;
import site.govana.vyzedesk.domain.*;
import site.govana.vyzedesk.repository.TicketAttachmentRepository;
import site.govana.vyzedesk.web.ResourceNotFoundException;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class AttachmentService {

    private static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;
    private static final int MAX_ATTACHMENTS_PER_TICKET = 10;
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/png", "image/jpeg", "image/webp", "image/gif", "application/pdf", "text/plain"
    );
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".png", ".jpg", ".jpeg", ".webp", ".gif", ".pdf", ".txt", ".log"
    );
    private static final Map<String, String> EXTENSION_TO_MIME = Map.of(
            ".png", "image/png",
            ".jpg", "image/jpeg",
            ".jpeg", "image/jpeg",
            ".webp", "image/webp",
            ".gif", "image/gif",
            ".pdf", "application/pdf",
            ".txt", "text/plain",
            ".log", "text/plain"
    );
    private static final List<String> DANGEROUS_MARKERS = List.of(
            "<script", "<!doctype", "<html", "<svg", "<?php", "<?xml"
    );

    private final TicketAttachmentRepository attachmentRepo;
    private final Path uploadRoot;

    public AttachmentService(TicketAttachmentRepository attachmentRepo, VyzeProperties properties) {
        this.attachmentRepo = attachmentRepo;
        this.uploadRoot = Path.of(properties.getStorage().getUploadsDir()).toAbsolutePath().normalize();
    }

    @Transactional
    public TicketAttachment store(Ticket ticket, ChatMessage chatMessage, UserAccount uploader, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return null;
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new IllegalArgumentException("Файл превышает максимальный размер 5 МБ.");
        }
        if (attachmentRepo.findByTicketOrderByCreatedAtAsc(ticket).size() >= MAX_ATTACHMENTS_PER_TICKET) {
            throw new IllegalArgumentException("Превышен лимит вложений на одну заявку (максимум 10).");
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        String ext = extractExtension(originalName);
        String contentType = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT).trim() : "";

        if (!ALLOWED_EXTENSIONS.contains(ext) || (!contentType.isEmpty() && !ALLOWED_CONTENT_TYPES.contains(contentType))) {
            throw new IllegalArgumentException("Недопустимый формат файла. Разрешены: PNG, JPG, WEBP, GIF, PDF, TXT, LOG.");
        }
        String expectedMime = EXTENSION_TO_MIME.get(ext);
        if (!contentType.isEmpty() && !contentType.equals(expectedMime)) {
            throw new IllegalArgumentException("Несоответствие типа файла и расширения.");
        }
        if (contentType.isEmpty()) {
            contentType = expectedMime;
        }

        validatePayloadSignature(file, ext);

        String storedName = UUID.randomUUID() + ext;
        try {
            Files.createDirectories(uploadRoot);
            Path destination = uploadRoot.resolve(storedName).normalize();
            if (!destination.startsWith(uploadRoot)) {
                throw new SecurityException("Недопустимый путь сохранения файла.");
            }
            Files.copy(file.getInputStream(), destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Не удалось сохранить вложение на диск.", ex);
        }

        return attachmentRepo.save(new TicketAttachment(
                ticket, chatMessage, uploader, originalName, storedName, contentType, file.getSize(), LocalDateTime.now()
        ));
    }

    @Transactional(readOnly = true)
    public List<TicketAttachment> getTicketOnlyAttachments(Ticket ticket) {
        return attachmentRepo.findByTicketOrderByCreatedAtAsc(ticket).stream()
                .filter(a -> a.getChatMessage() == null)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<Long, List<TicketAttachment>> getChatAttachmentsMap(Ticket ticket) {
        Map<Long, List<TicketAttachment>> map = new HashMap<>();
        for (TicketAttachment a : attachmentRepo.findByTicketOrderByCreatedAtAsc(ticket)) {
            if (a.getChatMessage() != null) {
                map.computeIfAbsent(a.getChatMessage().getId(), k -> new ArrayList<>()).add(a);
            }
        }
        return map;
    }

    @Transactional(readOnly = true)
    public LoadedAttachment loadAsResource(Long attachmentId, UserAccount viewer) {
        TicketAttachment meta = attachmentRepo.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Вложение с ID " + attachmentId + " не найдено."));
        Ticket ticket = meta.getTicket();
        if (viewer == null) {
            throw new AccessDeniedException("Требуется авторизация.");
        }
        if (viewer.getRole() == Role.EMPLOYEE) {
            if (ticket.getRequester() == null || !ticket.getRequester().getId().equals(viewer.getId())) {
                throw new AccessDeniedException("Нет доступа к вложению чужой заявки.");
            }
        }
        Path file = uploadRoot.resolve(meta.getStoredFilename()).normalize();
        if (!file.startsWith(uploadRoot) || !Files.exists(file)) {
            throw new ResourceNotFoundException("Файл вложения отсутствует на сервере.");
        }
        try {
            return new LoadedAttachment(meta, new UrlResource(file.toUri()));
        } catch (MalformedURLException ex) {
            throw new IllegalStateException("Ошибка чтения файла вложения.", ex);
        }
    }

    private void validatePayloadSignature(MultipartFile file, String ext) {
        byte[] head = new byte[512];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.read(head);
        } catch (IOException ex) {
            throw new IllegalStateException("Не удалось проверить содержимое файла.", ex);
        }
        if (read <= 0) {
            return;
        }
        // Windows PE (MZ)
        if (read >= 2 && head[0] == 0x4D && head[1] == 0x5A) {
            throw new IllegalArgumentException("Обнаружена сигнатура исполняемого файла (PE/EXE).");
        }
        // Linux ELF
        if (read >= 4 && head[0] == 0x7F && head[1] == 'E' && head[2] == 'L' && head[3] == 'F') {
            throw new IllegalArgumentException("Обнаружена сигнатура исполняемого файла (ELF).");
        }
        // ZIP / JAR
        if (read >= 4 && head[0] == 0x50 && head[1] == 0x4B && head[2] == 0x03 && head[3] == 0x04) {
            throw new IllegalArgumentException("Архивы и JAR-файлы запрещены к загрузке.");
        }
        // Shebang (#!)
        if (read >= 2 && head[0] == '#' && head[1] == '!') {
            throw new IllegalArgumentException("Скрипты запрещены к загрузке.");
        }
        boolean isBinaryDocOrImage = ext.equals(".png") || ext.equals(".jpg") || ext.equals(".jpeg")
                || ext.equals(".webp") || ext.equals(".gif") || ext.equals(".pdf");
        if (isBinaryDocOrImage) {
            String sample = new String(head, 0, read, StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
            for (String marker : DANGEROUS_MARKERS) {
                if (sample.contains(marker)) {
                    throw new IllegalArgumentException("Содержимое файла не соответствует безопасному формату.");
                }
            }
        }
    }

    private String sanitizeFilename(String raw) {
        if (raw == null || raw.isBlank()) {
            return "file.txt";
        }
        String name = Path.of(raw.replace("\\", "/")).getFileName().toString();
        name = name.replaceAll("[^a-zA-Zа-яА-ЯёЁ0-9._ -]", "_").trim();
        return name.isEmpty() ? "file.txt" : name;
    }

    private String extractExtension(String filename) {
        int idx = filename.lastIndexOf('.');
        return idx >= 0 ? filename.substring(idx).toLowerCase(Locale.ROOT) : "";
    }

    public record LoadedAttachment(TicketAttachment meta, Resource resource) {
    }
}
