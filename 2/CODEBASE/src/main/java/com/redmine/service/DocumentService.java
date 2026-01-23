package com.redmine.service;

import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.exception.ValidationException;
import com.redmine.model.dto.AttachmentDto;
import com.redmine.model.dto.DocumentDto;
import com.redmine.model.dto.DocumentRequest;
import com.redmine.model.entity.Attachment;
import com.redmine.model.entity.Document;
import com.redmine.model.entity.DocumentCategory;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.User;
import com.redmine.repository.DocumentCategoryRepository;
import com.redmine.repository.DocumentRepository;
import com.redmine.repository.ProjectRepository;
import com.redmine.security.AuthorizationService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DocumentService {

  private static final Logger log = LoggerFactory.getLogger(DocumentService.class);

  public static final String PERMISSION_VIEW_DOCUMENTS = "view_documents";
  public static final String PERMISSION_ADD_DOCUMENTS = "add_documents";
  public static final String PERMISSION_EDIT_DOCUMENTS = "edit_documents";
  public static final String PERMISSION_DELETE_DOCUMENTS = "delete_documents";

  private static final String CONTAINER_TYPE_DOCUMENT = "Document";

  private final DocumentRepository documentRepository;
  private final DocumentCategoryRepository categoryRepository;
  private final ProjectRepository projectRepository;
  private final AttachmentService attachmentService;
  private final AuthorizationService authorizationService;

  public DocumentService(
      DocumentRepository documentRepository,
      DocumentCategoryRepository categoryRepository,
      ProjectRepository projectRepository,
      AttachmentService attachmentService,
      AuthorizationService authorizationService) {
    this.documentRepository = documentRepository;
    this.categoryRepository = categoryRepository;
    this.projectRepository = projectRepository;
    this.attachmentService = attachmentService;
    this.authorizationService = authorizationService;
  }

  @Transactional(readOnly = true)
  public Document findById(Long id) {
    return documentRepository
        .findById(id)
        .orElseThrow(() -> new ResourceNotFoundException("Document", id));
  }

  @Transactional(readOnly = true)
  public Document findById(Long id, User user) {
    Document document = findById(id);
    Project project = getProject(document.getProjectId());

    if (!canViewDocuments(user, project)) {
      throw new ForbiddenException("You don't have permission to view this document");
    }

    return document;
  }

  @Transactional(readOnly = true)
  public List<Document> findByProjectId(Long projectId, User user) {
    Project project = getProject(projectId);

    if (!canViewDocuments(user, project)) {
      throw new ForbiddenException("You don't have permission to view documents in this project");
    }

    return documentRepository.findByProjectId(projectId);
  }

  @Transactional
  public Document create(Long projectId, DocumentRequest request, User user) {
    Project project = getProject(projectId);

    if (!canAddDocuments(user, project)) {
      throw new ForbiddenException("You don't have permission to add documents to this project");
    }

    validateRequest(request);

    Document document = new Document();
    document.setProjectId(projectId);
    document.setTitle(request.getTitle());
    document.setDescription(request.getDescription());
    document.setCategoryId(request.getCategoryId());
    document.setCreatedOn(Instant.now());

    if (request.getCategoryId() != null) {
      validateCategory(request.getCategoryId());
    }

    Document saved = documentRepository.save(document);
    log.info(
        "Created document {} in project {} by user {}", saved.getId(), projectId, user.getId());

    return saved;
  }

  @Transactional
  public Document update(Long id, DocumentRequest request, User user) {
    Document document = findById(id);
    Project project = getProject(document.getProjectId());

    if (!canEditDocuments(user, project)) {
      throw new ForbiddenException("You don't have permission to edit this document");
    }

    validateRequest(request);

    if (request.getTitle() != null) {
      document.setTitle(request.getTitle());
    }
    if (request.getDescription() != null) {
      document.setDescription(request.getDescription());
    }
    if (request.getCategoryId() != null) {
      validateCategory(request.getCategoryId());
      document.setCategoryId(request.getCategoryId());
    }

    Document saved = documentRepository.save(document);
    log.info("Updated document {} by user {}", id, user.getId());

    return saved;
  }

  @Transactional
  public void delete(Long id, User user) {
    Document document = findById(id);
    Project project = getProject(document.getProjectId());

    if (!canDeleteDocuments(user, project)) {
      throw new ForbiddenException("You don't have permission to delete this document");
    }

    List<Attachment> attachments = attachmentService.findByContainer(id, CONTAINER_TYPE_DOCUMENT);
    for (Attachment attachment : attachments) {
      attachmentService.delete(attachment.getId(), user);
    }

    documentRepository.delete(document);
    log.info("Deleted document {} by user {}", id, user.getId());
  }

  @Transactional
  public Attachment addAttachment(
      Long documentId, MultipartFile file, String description, User user) {
    Document document = findById(documentId);
    Project project = getProject(document.getProjectId());

    if (!canEditDocuments(user, project)) {
      throw new ForbiddenException("You don't have permission to add attachments to this document");
    }

    return attachmentService.upload(file, documentId, CONTAINER_TYPE_DOCUMENT, description, user);
  }

  @Transactional(readOnly = true)
  public List<Attachment> getAttachments(Long documentId, User user) {
    Document document = findById(documentId);
    Project project = getProject(document.getProjectId());

    if (!canViewDocuments(user, project)) {
      throw new ForbiddenException(
          "You don't have permission to view attachments for this document");
    }

    return attachmentService.findByContainer(documentId, CONTAINER_TYPE_DOCUMENT);
  }

  @Transactional(readOnly = true)
  public List<DocumentCategory> getCategories() {
    return categoryRepository.findByProjectIdIsNullOrderByPositionAsc();
  }

  @Transactional(readOnly = true)
  public List<DocumentCategory> getCategoriesForProject(Long projectId) {
    List<DocumentCategory> globalCategories =
        categoryRepository.findByProjectIdIsNullOrderByPositionAsc();
    List<DocumentCategory> projectCategories =
        categoryRepository.findByProjectIdOrderByPositionAsc(projectId);

    List<DocumentCategory> allCategories = new ArrayList<>(globalCategories);
    allCategories.addAll(projectCategories);
    return allCategories;
  }

  public DocumentDto toDto(Document document, String requestBaseUrl) {
    DocumentDto dto = new DocumentDto();
    dto.setId(document.getId());
    dto.setTitle(document.getTitle());
    dto.setDescription(document.getDescription());
    dto.setCreatedOn(document.getCreatedOn());

    if (document.getProject() != null) {
      dto.setProject(
          new DocumentDto.ProjectRef(
              document.getProject().getId(), document.getProject().getName()));
    } else if (document.getProjectId() != null) {
      Project project = projectRepository.findById(document.getProjectId()).orElse(null);
      if (project != null) {
        dto.setProject(new DocumentDto.ProjectRef(project.getId(), project.getName()));
      }
    }

    if (document.getCategory() != null) {
      dto.setCategory(
          new DocumentDto.CategoryRef(
              document.getCategory().getId(), document.getCategory().getName()));
    } else if (document.getCategoryId() != null) {
      categoryRepository
          .findById(document.getCategoryId())
          .ifPresent(
              category ->
                  dto.setCategory(
                      new DocumentDto.CategoryRef(category.getId(), category.getName())));
    }

    List<Attachment> attachments =
        attachmentService.findByContainer(document.getId(), CONTAINER_TYPE_DOCUMENT);
    if (!attachments.isEmpty()) {
      List<AttachmentDto> attachmentDtos =
          attachments.stream()
              .map(a -> attachmentService.toDto(a, requestBaseUrl))
              .collect(Collectors.toList());
      dto.setAttachments(attachmentDtos);
    }

    return dto;
  }

  private Project getProject(Long projectId) {
    return projectRepository
        .findById(projectId)
        .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
  }

  private void validateRequest(DocumentRequest request) {
    List<String> errors = new ArrayList<>();

    if (request.getTitle() == null || request.getTitle().isBlank()) {
      errors.add("Title is required");
    } else if (request.getTitle().length() > 255) {
      errors.add("Title must not exceed 255 characters");
    }

    if (!errors.isEmpty()) {
      throw new ValidationException(errors);
    }
  }

  private void validateCategory(Long categoryId) {
    if (!categoryRepository.existsById(categoryId)) {
      throw new ValidationException(List.of("Invalid category ID: " + categoryId));
    }
  }

  private boolean canViewDocuments(User user, Project project) {
    return authorizationService.hasPermission(user, project, PERMISSION_VIEW_DOCUMENTS);
  }

  private boolean canAddDocuments(User user, Project project) {
    return authorizationService.hasPermission(user, project, PERMISSION_ADD_DOCUMENTS);
  }

  private boolean canEditDocuments(User user, Project project) {
    return authorizationService.hasPermission(user, project, PERMISSION_EDIT_DOCUMENTS);
  }

  private boolean canDeleteDocuments(User user, Project project) {
    return authorizationService.hasPermission(user, project, PERMISSION_DELETE_DOCUMENTS);
  }
}
