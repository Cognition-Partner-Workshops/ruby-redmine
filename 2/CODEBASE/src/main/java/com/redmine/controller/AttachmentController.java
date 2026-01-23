package com.redmine.controller;

import com.redmine.model.dto.AttachmentDto;
import com.redmine.model.entity.Attachment;
import com.redmine.model.entity.User;
import com.redmine.service.AttachmentService;
import io.micrometer.core.annotation.Timed;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/attachments")
public class AttachmentController {

  private static final Logger log = LoggerFactory.getLogger(AttachmentController.class);

  private final AttachmentService attachmentService;

  public AttachmentController(AttachmentService attachmentService) {
    this.attachmentService = attachmentService;
  }

  @GetMapping({"/{id}.json", "/{id}"})
  @Timed(value = "attachments.show", description = "Show attachment metadata")
  public ResponseEntity<AttachmentResponse> show(
      @PathVariable Long id, @AuthenticationPrincipal User user, HttpServletRequest request) {

    log.debug("Showing attachment metadata: id={}", id);

    Attachment attachment = attachmentService.findById(id);
    String baseUrl = getBaseUrl(request);
    AttachmentDto dto = attachmentService.toDto(attachment, baseUrl);

    return ResponseEntity.ok(new AttachmentResponse(dto));
  }

  @GetMapping("/download/{id}")
  @Timed(value = "attachments.download", description = "Download attachment")
  public ResponseEntity<Resource> download(
      @PathVariable Long id, @AuthenticationPrincipal User user) {

    log.debug("Downloading attachment: id={}", id);

    Attachment attachment = attachmentService.findById(id);
    Resource resource = attachmentService.download(id);

    String contentType = attachment.getContentType();
    if (contentType == null || contentType.isBlank()) {
      contentType = "application/octet-stream";
    }

    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(contentType))
        .header(
            HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=\"" + attachment.getFilename() + "\"")
        .body(resource);
  }

  @GetMapping("/{id}/thumbnail")
  @Timed(value = "attachments.thumbnail", description = "Get attachment thumbnail")
  public ResponseEntity<Resource> thumbnail(
      @PathVariable Long id, @AuthenticationPrincipal User user) {

    log.debug("Getting thumbnail for attachment: id={}", id);

    Attachment attachment = attachmentService.findById(id);

    if (!attachment.isImage()) {
      return ResponseEntity.notFound().build();
    }

    Resource resource = attachmentService.getFile(id);

    String contentType = attachment.getContentType();
    if (contentType == null || contentType.isBlank()) {
      contentType = "image/png";
    }

    return ResponseEntity.ok().contentType(MediaType.parseMediaType(contentType)).body(resource);
  }

  @DeleteMapping({"/{id}.json", "/{id}"})
  @Timed(value = "attachments.delete", description = "Delete attachment")
  public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User user) {

    log.debug("Deleting attachment: id={}", id);

    attachmentService.delete(id, user);
    return ResponseEntity.ok().build();
  }

  private String getBaseUrl(HttpServletRequest request) {
    String scheme = request.getScheme();
    String serverName = request.getServerName();
    int serverPort = request.getServerPort();

    StringBuilder url = new StringBuilder();
    url.append(scheme).append("://").append(serverName);

    if ((scheme.equals("http") && serverPort != 80)
        || (scheme.equals("https") && serverPort != 443)) {
      url.append(":").append(serverPort);
    }

    return url.toString();
  }

  public static class AttachmentResponse {
    private AttachmentDto attachment;

    public AttachmentResponse() {}

    public AttachmentResponse(AttachmentDto attachment) {
      this.attachment = attachment;
    }

    public AttachmentDto getAttachment() {
      return attachment;
    }

    public void setAttachment(AttachmentDto attachment) {
      this.attachment = attachment;
    }
  }
}
