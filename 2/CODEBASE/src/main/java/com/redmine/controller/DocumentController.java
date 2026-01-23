package com.redmine.controller;

import com.redmine.model.dto.AttachmentDto;
import com.redmine.model.dto.DocumentDto;
import com.redmine.model.dto.DocumentListResponse;
import com.redmine.model.dto.DocumentRequest;
import com.redmine.model.dto.DocumentResponse;
import com.redmine.model.entity.Attachment;
import com.redmine.model.entity.Document;
import com.redmine.model.entity.User;
import com.redmine.service.AttachmentService;
import com.redmine.service.DocumentService;
import io.micrometer.core.annotation.Timed;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class DocumentController {

  private static final Logger log = LoggerFactory.getLogger(DocumentController.class);

  private final DocumentService documentService;
  private final AttachmentService attachmentService;

  public DocumentController(DocumentService documentService, AttachmentService attachmentService) {
    this.documentService = documentService;
    this.attachmentService = attachmentService;
  }

  @GetMapping({"/projects/{projectId}/documents.json", "/projects/{projectId}/documents"})
  @Timed(value = "documents.list", description = "List documents for a project")
  public ResponseEntity<DocumentListResponse> list(
      @PathVariable Long projectId,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "25") int limit,
      @AuthenticationPrincipal User user,
      HttpServletRequest request) {

    log.debug(
        "Listing documents for project: projectId={}, offset={}, limit={}",
        projectId,
        offset,
        limit);

    List<Document> documents = documentService.findByProjectId(projectId, user);
    String baseUrl = getBaseUrl(request);

    List<DocumentDto> dtos =
        documents.stream()
            .skip(offset)
            .limit(limit)
            .map(doc -> documentService.toDto(doc, baseUrl))
            .collect(Collectors.toList());

    return ResponseEntity.ok(new DocumentListResponse(dtos, documents.size(), offset, limit));
  }

  @GetMapping({"/documents/{id}.json", "/documents/{id}"})
  @Timed(value = "documents.show", description = "Show document details")
  public ResponseEntity<DocumentResponse> show(
      @PathVariable Long id, @AuthenticationPrincipal User user, HttpServletRequest request) {

    log.debug("Showing document: id={}", id);

    Document document = documentService.findById(id, user);
    String baseUrl = getBaseUrl(request);
    DocumentDto dto = documentService.toDto(document, baseUrl);

    return ResponseEntity.ok(new DocumentResponse(dto));
  }

  @PostMapping({"/projects/{projectId}/documents.json", "/projects/{projectId}/documents"})
  @Timed(value = "documents.create", description = "Create document")
  public ResponseEntity<DocumentResponse> create(
      @PathVariable Long projectId,
      @Valid @RequestBody Map<String, DocumentRequest> body,
      @AuthenticationPrincipal User user,
      HttpServletRequest request) {

    DocumentRequest docRequest = body.get("document");
    if (docRequest == null) {
      docRequest = new DocumentRequest();
    }

    log.debug("Creating document in project {} by user {}", projectId, user.getId());

    Document document = documentService.create(projectId, docRequest, user);
    String baseUrl = getBaseUrl(request);
    DocumentDto dto = documentService.toDto(document, baseUrl);

    return ResponseEntity.created(URI.create("/documents/" + document.getId() + ".json"))
        .body(new DocumentResponse(dto));
  }

  @PutMapping({"/documents/{id}.json", "/documents/{id}"})
  @Timed(value = "documents.update", description = "Update document")
  public ResponseEntity<DocumentResponse> update(
      @PathVariable Long id,
      @Valid @RequestBody Map<String, DocumentRequest> body,
      @AuthenticationPrincipal User user,
      HttpServletRequest request) {

    DocumentRequest docRequest = body.get("document");
    if (docRequest == null) {
      docRequest = new DocumentRequest();
    }

    log.debug("Updating document: id={}", id);

    Document document = documentService.update(id, docRequest, user);
    String baseUrl = getBaseUrl(request);
    DocumentDto dto = documentService.toDto(document, baseUrl);

    return ResponseEntity.ok(new DocumentResponse(dto));
  }

  @DeleteMapping({"/documents/{id}.json", "/documents/{id}"})
  @Timed(value = "documents.delete", description = "Delete document")
  public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User user) {

    log.debug("Deleting document: id={}", id);

    documentService.delete(id, user);
    return ResponseEntity.ok().build();
  }

  @PostMapping({"/documents/{id}/attachments.json", "/documents/{id}/attachments"})
  @Timed(value = "documents.add_attachment", description = "Add attachment to document")
  public ResponseEntity<AttachmentResponse> addAttachment(
      @PathVariable Long id,
      @RequestParam("file") MultipartFile file,
      @RequestParam(value = "description", required = false) String description,
      @AuthenticationPrincipal User user,
      HttpServletRequest request) {

    log.debug("Adding attachment to document: id={}", id);

    Attachment attachment = documentService.addAttachment(id, file, description, user);
    String baseUrl = getBaseUrl(request);
    AttachmentDto dto = attachmentService.toDto(attachment, baseUrl);

    return ResponseEntity.created(URI.create("/attachments/" + attachment.getId() + ".json"))
        .body(new AttachmentResponse(dto));
  }

  @GetMapping({"/documents/{id}/attachments.json", "/documents/{id}/attachments"})
  @Timed(value = "documents.list_attachments", description = "List document attachments")
  public ResponseEntity<AttachmentsResponse> listAttachments(
      @PathVariable Long id, @AuthenticationPrincipal User user, HttpServletRequest request) {

    log.debug("Listing attachments for document: id={}", id);

    List<Attachment> attachments = documentService.getAttachments(id, user);
    String baseUrl = getBaseUrl(request);

    List<AttachmentDto> dtos =
        attachments.stream()
            .map(a -> attachmentService.toDto(a, baseUrl))
            .collect(Collectors.toList());

    return ResponseEntity.ok(new AttachmentsResponse(dtos));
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

  public static class AttachmentsResponse {
    private List<AttachmentDto> attachments;

    public AttachmentsResponse() {}

    public AttachmentsResponse(List<AttachmentDto> attachments) {
      this.attachments = attachments;
    }

    public List<AttachmentDto> getAttachments() {
      return attachments;
    }

    public void setAttachments(List<AttachmentDto> attachments) {
      this.attachments = attachments;
    }
  }
}
