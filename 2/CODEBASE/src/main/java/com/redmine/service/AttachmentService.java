package com.redmine.service;

import com.redmine.exception.ResourceNotFoundException;
import com.redmine.exception.ValidationException;
import com.redmine.model.dto.AttachmentDto;
import com.redmine.model.entity.Attachment;
import com.redmine.model.entity.User;
import com.redmine.repository.AttachmentRepository;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AttachmentService {

  private static final Logger log = LoggerFactory.getLogger(AttachmentService.class);

  private static final Set<String> ALLOWED_CONTENT_TYPES =
      Set.of(
          "image/jpeg",
          "image/png",
          "image/gif",
          "image/webp",
          "image/svg+xml",
          "application/pdf",
          "application/zip",
          "application/x-gzip",
          "application/x-tar",
          "application/msword",
          "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
          "application/vnd.ms-excel",
          "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
          "application/vnd.ms-powerpoint",
          "application/vnd.openxmlformats-officedocument.presentationml.presentation",
          "text/plain",
          "text/csv",
          "text/html",
          "text/xml",
          "application/json",
          "application/xml");

  private final AttachmentRepository attachmentRepository;

  @Value("${redmine.attachments.storage-path:files}")
  private String storagePath;

  @Value("${redmine.attachments.max-size-bytes:5242880}")
  private long maxSizeBytes;

  @Value("${redmine.attachments.base-url:}")
  private String baseUrl;

  public AttachmentService(AttachmentRepository attachmentRepository) {
    this.attachmentRepository = attachmentRepository;
  }

  @PostConstruct
  public void init() {
    try {
      Path storageDir = Paths.get(storagePath);
      if (!Files.exists(storageDir)) {
        Files.createDirectories(storageDir);
        log.info("Created attachment storage directory: {}", storageDir.toAbsolutePath());
      }
    } catch (IOException e) {
      log.error("Failed to create attachment storage directory", e);
    }
  }

  @Transactional(readOnly = true)
  public Attachment findById(Long id) {
    return attachmentRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Attachment", id));
  }

  @Transactional(readOnly = true)
  public List<Attachment> findByContainer(Long containerId, String containerType) {
    return attachmentRepository.findByContainerIdAndContainerType(containerId, containerType);
  }

  @Transactional
  public Attachment upload(
      MultipartFile file, Long containerId, String containerType, String description, User author) {

    validateFile(file);

    String originalFilename = sanitizeFilename(file.getOriginalFilename());
    String diskFilename = generateDiskFilename(originalFilename);
    String digest = calculateDigest(file);

    Path targetPath = Paths.get(storagePath, diskFilename);
    try {
      Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
      log.info("Stored file {} as {}", originalFilename, diskFilename);
    } catch (IOException e) {
      log.error("Failed to store file {}", originalFilename, e);
      throw new ValidationException(List.of("Failed to store file"));
    }

    Attachment attachment = new Attachment();
    attachment.setFilename(originalFilename);
    attachment.setDiskFilename(diskFilename);
    attachment.setFilesize(file.getSize());
    attachment.setContentType(file.getContentType());
    attachment.setDigest(digest);
    attachment.setDownloads(0);
    attachment.setContainerId(containerId);
    attachment.setContainerType(containerType);
    attachment.setDescription(description);
    attachment.setAuthorId(author.getId());
    attachment.setCreatedOn(Instant.now());

    Attachment saved = attachmentRepository.save(attachment);
    log.info(
        "Created attachment {} for container {}:{} by user {}",
        saved.getId(),
        containerType,
        containerId,
        author.getId());

    return saved;
  }

  @Transactional
  public Resource download(Long id) {
    Attachment attachment = findById(id);

    Path filePath = Paths.get(storagePath, attachment.getDiskFilename());
    try {
      Resource resource = new UrlResource(filePath.toUri());
      if (!resource.exists() || !resource.isReadable()) {
        log.error("File not found or not readable: {}", filePath);
        throw new ResourceNotFoundException("Attachment file", id);
      }

      attachment.incrementDownloads();
      attachmentRepository.save(attachment);

      return resource;
    } catch (IOException e) {
      log.error("Failed to read file {}", filePath, e);
      throw new ResourceNotFoundException("Attachment file", id);
    }
  }

  @Transactional(readOnly = true)
  public Resource getFile(Long id) {
    Attachment attachment = findById(id);

    Path filePath = Paths.get(storagePath, attachment.getDiskFilename());
    try {
      Resource resource = new UrlResource(filePath.toUri());
      if (!resource.exists() || !resource.isReadable()) {
        log.error("File not found or not readable: {}", filePath);
        throw new ResourceNotFoundException("Attachment file", id);
      }
      return resource;
    } catch (IOException e) {
      log.error("Failed to read file {}", filePath, e);
      throw new ResourceNotFoundException("Attachment file", id);
    }
  }

  @Transactional
  public void delete(Long id, User user) {
    Attachment attachment = findById(id);

    Path filePath = Paths.get(storagePath, attachment.getDiskFilename());
    try {
      Files.deleteIfExists(filePath);
      log.info("Deleted file {} from disk", filePath);
    } catch (IOException e) {
      log.warn("Failed to delete file {} from disk", filePath, e);
    }

    attachmentRepository.delete(attachment);
    log.info("Deleted attachment {} by user {}", id, user.getId());
  }

  public AttachmentDto toDto(Attachment attachment, String requestBaseUrl) {
    AttachmentDto dto = new AttachmentDto();
    dto.setId(attachment.getId());
    dto.setFilename(attachment.getFilename());
    dto.setFilesize(attachment.getFilesize());
    dto.setContentType(attachment.getContentType());
    dto.setDescription(attachment.getDescription());
    dto.setDownloads(attachment.getDownloads());
    dto.setCreatedOn(attachment.getCreatedOn());

    String effectiveBaseUrl = baseUrl.isEmpty() ? requestBaseUrl : baseUrl;
    dto.setContentUrl(effectiveBaseUrl + "/attachments/download/" + attachment.getId());

    if (attachment.isImage()) {
      dto.setThumbnailUrl(effectiveBaseUrl + "/attachments/" + attachment.getId() + "/thumbnail");
    }

    if (attachment.getAuthor() != null) {
      dto.setAuthor(
          new AttachmentDto.AuthorRef(
              attachment.getAuthor().getId(), attachment.getAuthor().getFullName()));
    } else if (attachment.getAuthorId() != null) {
      dto.setAuthor(new AttachmentDto.AuthorRef(attachment.getAuthorId(), null));
    }

    return dto;
  }

  private void validateFile(MultipartFile file) {
    if (file == null || file.isEmpty()) {
      throw new ValidationException(List.of("File cannot be empty"));
    }

    if (file.getSize() > maxSizeBytes) {
      throw new ValidationException(
          List.of(
              String.format("File size exceeds maximum allowed size of %d bytes", maxSizeBytes)));
    }

    String contentType = file.getContentType();
    if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
      throw new ValidationException(
          List.of(String.format("Content type '%s' is not allowed", contentType)));
    }
  }

  private String sanitizeFilename(String filename) {
    if (filename == null || filename.isBlank()) {
      return "unnamed";
    }
    return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
  }

  private String generateDiskFilename(String originalFilename) {
    String timestamp = String.valueOf(System.currentTimeMillis());
    String uuid = UUID.randomUUID().toString().substring(0, 8);
    String extension = "";
    int dotIndex = originalFilename.lastIndexOf('.');
    if (dotIndex > 0) {
      extension = originalFilename.substring(dotIndex);
    }
    return timestamp + "_" + uuid + extension;
  }

  private String calculateDigest(MultipartFile file) {
    try (InputStream is = file.getInputStream()) {
      MessageDigest md = MessageDigest.getInstance("SHA-256");
      byte[] buffer = new byte[8192];
      int bytesRead;
      while ((bytesRead = is.read(buffer)) != -1) {
        md.update(buffer, 0, bytesRead);
      }
      byte[] digest = md.digest();
      StringBuilder sb = new StringBuilder();
      for (byte b : digest) {
        sb.append(String.format("%02x", b));
      }
      return sb.toString();
    } catch (IOException | NoSuchAlgorithmException e) {
      log.error("Failed to calculate file digest", e);
      return UUID.randomUUID().toString().replace("-", "");
    }
  }

  public boolean isAllowedContentType(String contentType) {
    return contentType != null && ALLOWED_CONTENT_TYPES.contains(contentType);
  }

  public Set<String> getAllowedContentTypes() {
    return ALLOWED_CONTENT_TYPES;
  }

  public long getMaxSizeBytes() {
    return maxSizeBytes;
  }
}
