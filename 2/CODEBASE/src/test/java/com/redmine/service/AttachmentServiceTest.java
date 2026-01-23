package com.redmine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.redmine.exception.ResourceNotFoundException;
import com.redmine.exception.ValidationException;
import com.redmine.model.dto.AttachmentDto;
import com.redmine.model.entity.Attachment;
import com.redmine.model.entity.User;
import com.redmine.repository.AttachmentRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

@ExtendWith(MockitoExtension.class)
class AttachmentServiceTest {

  @Mock private AttachmentRepository attachmentRepository;

  @TempDir Path tempDir;

  private AttachmentService attachmentService;

  @BeforeEach
  void setUp() {
    attachmentService = new AttachmentService(attachmentRepository);
    ReflectionTestUtils.setField(attachmentService, "storagePath", tempDir.toString());
    ReflectionTestUtils.setField(attachmentService, "maxSizeBytes", 5242880L);
    ReflectionTestUtils.setField(attachmentService, "baseUrl", "");
  }

  @Test
  void findById_existingAttachment_returnsAttachment() {
    Attachment attachment = createTestAttachment();
    when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

    Attachment result = attachmentService.findById(1L);

    assertNotNull(result);
    assertEquals(1L, result.getId());
    assertEquals("test.txt", result.getFilename());
  }

  @Test
  void findById_nonExistingAttachment_throwsException() {
    when(attachmentRepository.findById(999L)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> attachmentService.findById(999L));
  }

  @Test
  void findByContainer_returnsAttachments() {
    Attachment attachment = createTestAttachment();
    when(attachmentRepository.findByContainerIdAndContainerType(1L, "Issue"))
        .thenReturn(List.of(attachment));

    List<Attachment> result = attachmentService.findByContainer(1L, "Issue");

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("test.txt", result.get(0).getFilename());
  }

  @Test
  void upload_validFile_createsAttachment() throws IOException {
    MultipartFile file = createMockMultipartFile("test.txt", "text/plain", "Hello World");
    User author = createTestUser();

    Attachment savedAttachment = createTestAttachment();
    when(attachmentRepository.save(any(Attachment.class))).thenReturn(savedAttachment);

    Attachment result = attachmentService.upload(file, 1L, "Issue", "Test description", author);

    assertNotNull(result);
    verify(attachmentRepository).save(any(Attachment.class));

    ArgumentCaptor<Attachment> captor = ArgumentCaptor.forClass(Attachment.class);
    verify(attachmentRepository).save(captor.capture());
    Attachment captured = captor.getValue();
    assertEquals("test.txt", captured.getFilename());
    assertEquals("text/plain", captured.getContentType());
    assertEquals(1L, captured.getContainerId());
    assertEquals("Issue", captured.getContainerType());
    assertEquals("Test description", captured.getDescription());
    assertEquals(author.getId(), captured.getAuthorId());
  }

  @Test
  void upload_emptyFile_throwsValidationException() {
    MultipartFile file = mock(MultipartFile.class);
    when(file.isEmpty()).thenReturn(true);
    User author = createTestUser();

    ValidationException exception =
        assertThrows(
            ValidationException.class,
            () -> attachmentService.upload(file, 1L, "Issue", "desc", author));

    assertTrue(exception.getErrors().contains("File cannot be empty"));
  }

  @Test
  void upload_fileTooLarge_throwsValidationException() throws IOException {
    MultipartFile file = mock(MultipartFile.class);
    when(file.isEmpty()).thenReturn(false);
    when(file.getSize()).thenReturn(10000000L);
    User author = createTestUser();

    ValidationException exception =
        assertThrows(
            ValidationException.class,
            () -> attachmentService.upload(file, 1L, "Issue", "desc", author));

    assertTrue(exception.getErrors().get(0).contains("exceeds maximum allowed size"));
  }

  @Test
  void upload_invalidContentType_throwsValidationException() throws IOException {
    MultipartFile file = mock(MultipartFile.class);
    when(file.isEmpty()).thenReturn(false);
    when(file.getSize()).thenReturn(1000L);
    when(file.getContentType()).thenReturn("application/x-executable");
    User author = createTestUser();

    ValidationException exception =
        assertThrows(
            ValidationException.class,
            () -> attachmentService.upload(file, 1L, "Issue", "desc", author));

    assertTrue(exception.getErrors().get(0).contains("not allowed"));
  }

  @Test
  void download_existingFile_returnsResourceAndIncrementsDownloads() throws IOException {
    Attachment attachment = createTestAttachment();
    attachment.setDiskFilename("test_disk.txt");
    attachment.setDownloads(5);

    Path testFile = tempDir.resolve("test_disk.txt");
    Files.writeString(testFile, "Test content");

    when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));
    when(attachmentRepository.save(any(Attachment.class))).thenReturn(attachment);

    Resource result = attachmentService.download(1L);

    assertNotNull(result);
    assertTrue(result.exists());

    ArgumentCaptor<Attachment> captor = ArgumentCaptor.forClass(Attachment.class);
    verify(attachmentRepository).save(captor.capture());
    assertEquals(6, captor.getValue().getDownloads());
  }

  @Test
  void download_nonExistingFile_throwsException() {
    Attachment attachment = createTestAttachment();
    attachment.setDiskFilename("nonexistent.txt");
    when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

    assertThrows(ResourceNotFoundException.class, () -> attachmentService.download(1L));
  }

  @Test
  void delete_existingAttachment_deletesFileAndRecord() throws IOException {
    Attachment attachment = createTestAttachment();
    attachment.setDiskFilename("to_delete.txt");

    Path testFile = tempDir.resolve("to_delete.txt");
    Files.writeString(testFile, "Test content");
    assertTrue(Files.exists(testFile));

    when(attachmentRepository.findById(1L)).thenReturn(Optional.of(attachment));

    User user = createTestUser();
    attachmentService.delete(1L, user);

    assertFalse(Files.exists(testFile));
    verify(attachmentRepository).delete(attachment);
  }

  @Test
  void delete_nonExistingAttachment_throwsException() {
    when(attachmentRepository.findById(999L)).thenReturn(Optional.empty());
    User user = createTestUser();

    assertThrows(ResourceNotFoundException.class, () -> attachmentService.delete(999L, user));
    verify(attachmentRepository, never()).delete(any());
  }

  @Test
  void toDto_convertsAttachmentToDto() {
    Attachment attachment = createTestAttachment();
    attachment.setDescription("Test description");
    attachment.setDownloads(10);

    AttachmentDto dto = attachmentService.toDto(attachment, "http://localhost:8080");

    assertEquals(1L, dto.getId());
    assertEquals("test.txt", dto.getFilename());
    assertEquals(1024L, dto.getFilesize());
    assertEquals("text/plain", dto.getContentType());
    assertEquals("Test description", dto.getDescription());
    assertEquals(10, dto.getDownloads());
    assertEquals("http://localhost:8080/attachments/download/1", dto.getContentUrl());
  }

  @Test
  void toDto_imageAttachment_includesThumbnailUrl() {
    Attachment attachment = createTestAttachment();
    attachment.setContentType("image/png");

    AttachmentDto dto = attachmentService.toDto(attachment, "http://localhost:8080");

    assertNotNull(dto.getThumbnailUrl());
    assertEquals("http://localhost:8080/attachments/1/thumbnail", dto.getThumbnailUrl());
  }

  @Test
  void isAllowedContentType_validType_returnsTrue() {
    assertTrue(attachmentService.isAllowedContentType("image/jpeg"));
    assertTrue(attachmentService.isAllowedContentType("application/pdf"));
    assertTrue(attachmentService.isAllowedContentType("text/plain"));
  }

  @Test
  void isAllowedContentType_invalidType_returnsFalse() {
    assertFalse(attachmentService.isAllowedContentType("application/x-executable"));
    assertFalse(attachmentService.isAllowedContentType("application/x-shellscript"));
    assertFalse(attachmentService.isAllowedContentType(null));
  }

  @Test
  void getAllowedContentTypes_returnsNonEmptySet() {
    assertFalse(attachmentService.getAllowedContentTypes().isEmpty());
    assertTrue(attachmentService.getAllowedContentTypes().contains("image/jpeg"));
  }

  @Test
  void getMaxSizeBytes_returnsConfiguredValue() {
    assertEquals(5242880L, attachmentService.getMaxSizeBytes());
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
    attachment.setContainerType("Issue");
    attachment.setAuthorId(1L);
    attachment.setCreatedOn(Instant.now());
    return attachment;
  }

  private User createTestUser() {
    User user = new User();
    user.setId(1L);
    user.setLogin("testuser");
    user.setFirstname("Test");
    user.setLastname("User");
    return user;
  }

  private MultipartFile createMockMultipartFile(String filename, String contentType, String content)
      throws IOException {
    MultipartFile file = mock(MultipartFile.class);
    when(file.isEmpty()).thenReturn(false);
    when(file.getOriginalFilename()).thenReturn(filename);
    when(file.getContentType()).thenReturn(contentType);
    when(file.getSize()).thenReturn((long) content.length());
    when(file.getInputStream()).thenReturn(new ByteArrayInputStream(content.getBytes()));
    return file;
  }
}
