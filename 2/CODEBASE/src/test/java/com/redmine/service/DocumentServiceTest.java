package com.redmine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.exception.ValidationException;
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
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

  @Mock private DocumentRepository documentRepository;
  @Mock private DocumentCategoryRepository categoryRepository;
  @Mock private ProjectRepository projectRepository;
  @Mock private AttachmentService attachmentService;
  @Mock private AuthorizationService authorizationService;

  private DocumentService documentService;

  @BeforeEach
  void setUp() {
    documentService =
        new DocumentService(
            documentRepository,
            categoryRepository,
            projectRepository,
            attachmentService,
            authorizationService);
  }

  @Test
  void findById_existingDocument_returnsDocument() {
    Document document = createTestDocument();
    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));

    Document result = documentService.findById(1L);

    assertNotNull(result);
    assertEquals(1L, result.getId());
    assertEquals("Test Document", result.getTitle());
  }

  @Test
  void findById_nonExistingDocument_throwsException() {
    when(documentRepository.findById(999L)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> documentService.findById(999L));
  }

  @Test
  void findById_withUser_hasPermission_returnsDocument() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_VIEW_DOCUMENTS))
        .thenReturn(true);

    Document result = documentService.findById(1L, user);

    assertNotNull(result);
    assertEquals(1L, result.getId());
  }

  @Test
  void findById_withUser_noPermission_throwsForbiddenException() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_VIEW_DOCUMENTS))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> documentService.findById(1L, user));
  }

  @Test
  void findByProjectId_hasPermission_returnsDocuments() {
    Project project = createTestProject();
    User user = createTestUser();
    Document document = createTestDocument();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_VIEW_DOCUMENTS))
        .thenReturn(true);
    when(documentRepository.findByProjectId(1L)).thenReturn(List.of(document));

    List<Document> result = documentService.findByProjectId(1L, user);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("Test Document", result.get(0).getTitle());
  }

  @Test
  void findByProjectId_noPermission_throwsForbiddenException() {
    Project project = createTestProject();
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_VIEW_DOCUMENTS))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> documentService.findByProjectId(1L, user));
  }

  @Test
  void create_validRequest_createsDocument() {
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = createTestRequest();
    Document savedDocument = createTestDocument();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_ADD_DOCUMENTS))
        .thenReturn(true);
    when(documentRepository.save(any(Document.class))).thenReturn(savedDocument);

    Document result = documentService.create(1L, request, user);

    assertNotNull(result);
    verify(documentRepository).save(any(Document.class));

    ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
    verify(documentRepository).save(captor.capture());
    Document captured = captor.getValue();
    assertEquals("Test Document", captured.getTitle());
    assertEquals("Test description", captured.getDescription());
    assertEquals(1L, captured.getProjectId());
  }

  @Test
  void create_noPermission_throwsForbiddenException() {
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = createTestRequest();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_ADD_DOCUMENTS))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> documentService.create(1L, request, user));
    verify(documentRepository, never()).save(any());
  }

  @Test
  void create_emptyTitle_throwsValidationException() {
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = new DocumentRequest();
    request.setTitle("");

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_ADD_DOCUMENTS))
        .thenReturn(true);

    ValidationException exception =
        assertThrows(ValidationException.class, () -> documentService.create(1L, request, user));
    assertTrue(exception.getErrors().contains("Title is required"));
  }

  @Test
  void create_titleTooLong_throwsValidationException() {
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = new DocumentRequest();
    request.setTitle("a".repeat(256));

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_ADD_DOCUMENTS))
        .thenReturn(true);

    ValidationException exception =
        assertThrows(ValidationException.class, () -> documentService.create(1L, request, user));
    assertTrue(exception.getErrors().get(0).contains("255 characters"));
  }

  @Test
  void create_withCategory_validatesCategory() {
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = createTestRequest();
    request.setCategoryId(1L);
    Document savedDocument = createTestDocument();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_ADD_DOCUMENTS))
        .thenReturn(true);
    when(categoryRepository.existsById(1L)).thenReturn(true);
    when(documentRepository.save(any(Document.class))).thenReturn(savedDocument);

    Document result = documentService.create(1L, request, user);

    assertNotNull(result);
    verify(categoryRepository).existsById(1L);
  }

  @Test
  void create_withInvalidCategory_throwsValidationException() {
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = createTestRequest();
    request.setCategoryId(999L);

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_ADD_DOCUMENTS))
        .thenReturn(true);
    when(categoryRepository.existsById(999L)).thenReturn(false);

    ValidationException exception =
        assertThrows(ValidationException.class, () -> documentService.create(1L, request, user));
    assertTrue(exception.getErrors().get(0).contains("Invalid category ID"));
  }

  @Test
  void update_validRequest_updatesDocument() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = new DocumentRequest();
    request.setTitle("Updated Title");
    request.setDescription("Updated description");

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_EDIT_DOCUMENTS))
        .thenReturn(true);
    when(documentRepository.save(any(Document.class))).thenReturn(document);

    Document result = documentService.update(1L, request, user);

    assertNotNull(result);
    verify(documentRepository).save(any(Document.class));
  }

  @Test
  void update_noPermission_throwsForbiddenException() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();
    DocumentRequest request = createTestRequest();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_EDIT_DOCUMENTS))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> documentService.update(1L, request, user));
    verify(documentRepository, never()).save(any());
  }

  @Test
  void delete_hasPermission_deletesDocumentAndAttachments() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();
    Attachment attachment = createTestAttachment();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_DELETE_DOCUMENTS))
        .thenReturn(true);
    when(attachmentService.findByContainer(1L, "Document")).thenReturn(List.of(attachment));

    documentService.delete(1L, user);

    verify(attachmentService).delete(attachment.getId(), user);
    verify(documentRepository).delete(document);
  }

  @Test
  void delete_noPermission_throwsForbiddenException() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_DELETE_DOCUMENTS))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> documentService.delete(1L, user));
    verify(documentRepository, never()).delete(any());
  }

  @Test
  void addAttachment_hasPermission_addsAttachment() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();
    MultipartFile file = mock(MultipartFile.class);
    Attachment attachment = createTestAttachment();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_EDIT_DOCUMENTS))
        .thenReturn(true);
    when(attachmentService.upload(file, 1L, "Document", "Test description", user))
        .thenReturn(attachment);

    Attachment result = documentService.addAttachment(1L, file, "Test description", user);

    assertNotNull(result);
    verify(attachmentService).upload(file, 1L, "Document", "Test description", user);
  }

  @Test
  void addAttachment_noPermission_throwsForbiddenException() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();
    MultipartFile file = mock(MultipartFile.class);

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_EDIT_DOCUMENTS))
        .thenReturn(false);

    assertThrows(
        ForbiddenException.class, () -> documentService.addAttachment(1L, file, "desc", user));
    verify(attachmentService, never()).upload(any(), anyLong(), anyString(), anyString(), any());
  }

  @Test
  void getAttachments_hasPermission_returnsAttachments() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();
    Attachment attachment = createTestAttachment();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_VIEW_DOCUMENTS))
        .thenReturn(true);
    when(attachmentService.findByContainer(1L, "Document")).thenReturn(List.of(attachment));

    List<Attachment> result = documentService.getAttachments(1L, user);

    assertNotNull(result);
    assertEquals(1, result.size());
  }

  @Test
  void getAttachments_noPermission_throwsForbiddenException() {
    Document document = createTestDocument();
    Project project = createTestProject();
    User user = createTestUser();

    when(documentRepository.findById(1L)).thenReturn(Optional.of(document));
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, DocumentService.PERMISSION_VIEW_DOCUMENTS))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> documentService.getAttachments(1L, user));
  }

  @Test
  void getCategories_returnsGlobalCategories() {
    DocumentCategory category = createTestCategory();
    when(categoryRepository.findByProjectIdIsNullOrderByPositionAsc())
        .thenReturn(List.of(category));

    List<DocumentCategory> result = documentService.getCategories();

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("Test Category", result.get(0).getName());
  }

  @Test
  void getCategoriesForProject_returnsCombinedCategories() {
    DocumentCategory globalCategory = createTestCategory();
    DocumentCategory projectCategory = createTestCategory();
    projectCategory.setId(2L);
    projectCategory.setName("Project Category");
    projectCategory.setProjectId(1L);

    when(categoryRepository.findByProjectIdIsNullOrderByPositionAsc())
        .thenReturn(List.of(globalCategory));
    when(categoryRepository.findByProjectIdOrderByPositionAsc(1L))
        .thenReturn(List.of(projectCategory));

    List<DocumentCategory> result = documentService.getCategoriesForProject(1L);

    assertNotNull(result);
    assertEquals(2, result.size());
  }

  @Test
  void toDto_convertsDocumentToDto() {
    Document document = createTestDocument();
    Project project = createTestProject();
    DocumentCategory category = createTestCategory();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(categoryRepository.findById(1L)).thenReturn(Optional.of(category));
    when(attachmentService.findByContainer(1L, "Document")).thenReturn(Collections.emptyList());

    DocumentDto dto = documentService.toDto(document, "http://localhost:8080");

    assertEquals(1L, dto.getId());
    assertEquals("Test Document", dto.getTitle());
    assertEquals("Test description", dto.getDescription());
    assertNotNull(dto.getProject());
    assertEquals(1L, dto.getProject().getId());
    assertEquals("Test Project", dto.getProject().getName());
    assertNotNull(dto.getCategory());
    assertEquals(1L, dto.getCategory().getId());
    assertEquals("Test Category", dto.getCategory().getName());
  }

  @Test
  void toDto_withAttachments_includesAttachments() {
    Document document = createTestDocument();
    Project project = createTestProject();
    Attachment attachment = createTestAttachment();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(categoryRepository.findById(1L)).thenReturn(Optional.of(createTestCategory()));
    when(attachmentService.findByContainer(1L, "Document")).thenReturn(List.of(attachment));
    when(attachmentService.toDto(eq(attachment), anyString()))
        .thenReturn(createTestAttachmentDto());

    DocumentDto dto = documentService.toDto(document, "http://localhost:8080");

    assertNotNull(dto.getAttachments());
    assertEquals(1, dto.getAttachments().size());
  }

  private Document createTestDocument() {
    Document document = new Document();
    document.setId(1L);
    document.setProjectId(1L);
    document.setCategoryId(1L);
    document.setTitle("Test Document");
    document.setDescription("Test description");
    document.setCreatedOn(Instant.now());
    return document;
  }

  private Project createTestProject() {
    Project project = new Project();
    project.setId(1L);
    project.setName("Test Project");
    project.setIdentifier("test-project");
    project.setStatus(Project.STATUS_ACTIVE);
    return project;
  }

  private User createTestUser() {
    User user = new User();
    user.setId(1L);
    user.setLogin("testuser");
    user.setFirstname("Test");
    user.setLastname("User");
    return user;
  }

  private DocumentRequest createTestRequest() {
    DocumentRequest request = new DocumentRequest();
    request.setTitle("Test Document");
    request.setDescription("Test description");
    return request;
  }

  private DocumentCategory createTestCategory() {
    DocumentCategory category = new DocumentCategory();
    category.setId(1L);
    category.setName("Test Category");
    category.setPosition(1);
    return category;
  }

  private Attachment createTestAttachment() {
    Attachment attachment = new Attachment();
    attachment.setId(1L);
    attachment.setFilename("test.txt");
    attachment.setDiskFilename("test_disk.txt");
    attachment.setFilesize(1024L);
    attachment.setContentType("text/plain");
    attachment.setDigest("abc123");
    attachment.setDownloads(0);
    attachment.setContainerId(1L);
    attachment.setContainerType("Document");
    attachment.setCreatedOn(Instant.now());
    return attachment;
  }

  private com.redmine.model.dto.AttachmentDto createTestAttachmentDto() {
    com.redmine.model.dto.AttachmentDto dto = new com.redmine.model.dto.AttachmentDto();
    dto.setId(1L);
    dto.setFilename("test.txt");
    dto.setFilesize(1024L);
    dto.setContentType("text/plain");
    return dto;
  }
}
