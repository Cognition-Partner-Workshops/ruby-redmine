package com.redmine.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.model.dto.AttachmentDto;
import com.redmine.model.dto.DocumentDto;
import com.redmine.model.dto.DocumentRequest;
import com.redmine.model.entity.Attachment;
import com.redmine.model.entity.Document;
import com.redmine.model.entity.User;
import com.redmine.repository.UserRepository;
import com.redmine.service.AttachmentService;
import com.redmine.service.DocumentService;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentControllerTest {

  @Autowired private MockMvc mockMvc;

  @Autowired private ObjectMapper objectMapper;

  @MockBean private DocumentService documentService;

  @MockBean private AttachmentService attachmentService;

  @MockBean private UserRepository userRepository;

  private User testUser;
  private Document testDocument;
  private DocumentDto testDocumentDto;

  @BeforeEach
  void setUp() {
    testUser = createTestUser();
    testDocument = createTestDocument();
    testDocumentDto = createTestDocumentDto();

    when(userRepository.findByApiKey("valid-api-key")).thenReturn(Optional.of(testUser));
  }

  @Test
  void list_returnsDocuments() throws Exception {
    when(documentService.findByProjectId(eq(1L), any(User.class)))
        .thenReturn(List.of(testDocument));
    when(documentService.toDto(any(Document.class), anyString())).thenReturn(testDocumentDto);

    mockMvc
        .perform(get("/projects/1/documents.json").header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.documents").isArray())
        .andExpect(jsonPath("$.documents[0].id").value(1))
        .andExpect(jsonPath("$.documents[0].title").value("Test Document"));
  }

  @Test
  void list_withPagination_appliesOffsetAndLimit() throws Exception {
    Document doc1 = createTestDocument();
    Document doc2 = createTestDocument();
    doc2.setId(2L);
    doc2.setTitle("Second Document");

    when(documentService.findByProjectId(eq(1L), any(User.class))).thenReturn(List.of(doc1, doc2));
    when(documentService.toDto(any(Document.class), anyString())).thenReturn(testDocumentDto);

    mockMvc
        .perform(
            get("/projects/1/documents.json")
                .param("offset", "0")
                .param("limit", "1")
                .header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.documents").isArray())
        .andExpect(jsonPath("$.totalCount").value(2))
        .andExpect(jsonPath("$.offset").value(0))
        .andExpect(jsonPath("$.limit").value(1));
  }

  @Test
  void show_existingDocument_returnsDocument() throws Exception {
    when(documentService.findById(eq(1L), any(User.class))).thenReturn(testDocument);
    when(documentService.toDto(any(Document.class), anyString())).thenReturn(testDocumentDto);

    mockMvc
        .perform(get("/documents/1.json").header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.document.id").value(1))
        .andExpect(jsonPath("$.document.title").value("Test Document"));
  }

  @Test
  void show_nonExistingDocument_returns404() throws Exception {
    when(documentService.findById(eq(999L), any(User.class)))
        .thenThrow(new ResourceNotFoundException("Document", 999L));

    mockMvc
        .perform(get("/documents/999.json").header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isNotFound());
  }

  @Test
  void show_noPermission_returns403() throws Exception {
    when(documentService.findById(eq(1L), any(User.class)))
        .thenThrow(new ForbiddenException("No permission"));

    mockMvc
        .perform(get("/documents/1.json").header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isForbidden());
  }

  @Test
  void create_validRequest_createsDocument() throws Exception {
    DocumentRequest request = new DocumentRequest();
    request.setTitle("New Document");
    request.setDescription("New description");

    when(documentService.create(eq(1L), any(DocumentRequest.class), any(User.class)))
        .thenReturn(testDocument);
    when(documentService.toDto(any(Document.class), anyString())).thenReturn(testDocumentDto);

    mockMvc
        .perform(
            post("/projects/1/documents.json")
                .header("X-Redmine-API-Key", "valid-api-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("document", request))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.document.id").value(1))
        .andExpect(jsonPath("$.document.title").value("Test Document"));
  }

  @Test
  void create_noPermission_returns403() throws Exception {
    DocumentRequest request = new DocumentRequest();
    request.setTitle("New Document");

    when(documentService.create(eq(1L), any(DocumentRequest.class), any(User.class)))
        .thenThrow(new ForbiddenException("No permission"));

    mockMvc
        .perform(
            post("/projects/1/documents.json")
                .header("X-Redmine-API-Key", "valid-api-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("document", request))))
        .andExpect(status().isForbidden());
  }

  @Test
  void update_validRequest_updatesDocument() throws Exception {
    DocumentRequest request = new DocumentRequest();
    request.setTitle("Updated Document");

    when(documentService.update(eq(1L), any(DocumentRequest.class), any(User.class)))
        .thenReturn(testDocument);
    when(documentService.toDto(any(Document.class), anyString())).thenReturn(testDocumentDto);

    mockMvc
        .perform(
            put("/documents/1.json")
                .header("X-Redmine-API-Key", "valid-api-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("document", request))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.document.id").value(1));
  }

  @Test
  void update_noPermission_returns403() throws Exception {
    DocumentRequest request = new DocumentRequest();
    request.setTitle("Updated Document");

    when(documentService.update(eq(1L), any(DocumentRequest.class), any(User.class)))
        .thenThrow(new ForbiddenException("No permission"));

    mockMvc
        .perform(
            put("/documents/1.json")
                .header("X-Redmine-API-Key", "valid-api-key")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("document", request))))
        .andExpect(status().isForbidden());
  }

  @Test
  void delete_existingDocument_deletesDocument() throws Exception {
    mockMvc
        .perform(delete("/documents/1.json").header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isOk());

    verify(documentService).delete(eq(1L), any(User.class));
  }

  @Test
  void delete_noPermission_returns403() throws Exception {
    org.mockito.Mockito.doThrow(new ForbiddenException("No permission"))
        .when(documentService)
        .delete(eq(1L), any(User.class));

    mockMvc
        .perform(delete("/documents/1.json").header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isForbidden());
  }

  @Test
  void addAttachment_validFile_addsAttachment() throws Exception {
    MockMultipartFile file =
        new MockMultipartFile("file", "test.txt", "text/plain", "Test content".getBytes());

    Attachment attachment = createTestAttachment();
    AttachmentDto attachmentDto = createTestAttachmentDto();

    when(documentService.addAttachment(eq(1L), any(), anyString(), any(User.class)))
        .thenReturn(attachment);
    when(attachmentService.toDto(any(Attachment.class), anyString())).thenReturn(attachmentDto);

    mockMvc
        .perform(
            multipart("/documents/1/attachments.json")
                .file(file)
                .param("description", "Test attachment")
                .header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.attachment.id").value(1))
        .andExpect(jsonPath("$.attachment.filename").value("test.txt"));
  }

  @Test
  void listAttachments_returnsAttachments() throws Exception {
    Attachment attachment = createTestAttachment();
    AttachmentDto attachmentDto = createTestAttachmentDto();

    when(documentService.getAttachments(eq(1L), any(User.class))).thenReturn(List.of(attachment));
    when(attachmentService.toDto(any(Attachment.class), anyString())).thenReturn(attachmentDto);

    mockMvc
        .perform(get("/documents/1/attachments.json").header("X-Redmine-API-Key", "valid-api-key"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.attachments").isArray())
        .andExpect(jsonPath("$.attachments[0].id").value(1))
        .andExpect(jsonPath("$.attachments[0].filename").value("test.txt"));
  }

  @Test
  void unauthenticated_returns401() throws Exception {
    mockMvc.perform(get("/documents/1.json")).andExpect(status().isUnauthorized());
  }

  private User createTestUser() {
    User user = new User();
    user.setId(1L);
    user.setLogin("testuser");
    user.setFirstname("Test");
    user.setLastname("User");
    user.setStatus(User.STATUS_ACTIVE);
    return user;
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

  private DocumentDto createTestDocumentDto() {
    DocumentDto dto = new DocumentDto();
    dto.setId(1L);
    dto.setTitle("Test Document");
    dto.setDescription("Test description");
    dto.setCreatedOn(Instant.now());
    dto.setProject(new DocumentDto.ProjectRef(1L, "Test Project"));
    dto.setCategory(new DocumentDto.CategoryRef(1L, "Test Category"));
    return dto;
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

  private AttachmentDto createTestAttachmentDto() {
    AttachmentDto dto = new AttachmentDto();
    dto.setId(1L);
    dto.setFilename("test.txt");
    dto.setFilesize(1024L);
    dto.setContentType("text/plain");
    dto.setContentUrl("http://localhost:8080/attachments/download/1");
    return dto;
  }
}
