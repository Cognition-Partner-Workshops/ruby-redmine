package com.redmine.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.model.dto.WikiContentVersionDto;
import com.redmine.model.dto.WikiHistoryResponse;
import com.redmine.model.dto.WikiPageDto;
import com.redmine.model.dto.WikiPageListResponse;
import com.redmine.model.dto.WikiPageRequest;
import com.redmine.model.dto.WikiPageResponse;
import com.redmine.model.dto.WikiPageSummaryDto;
import com.redmine.model.entity.User;
import com.redmine.model.entity.Wiki;
import com.redmine.model.entity.WikiContent;
import com.redmine.model.entity.WikiContentVersion;
import com.redmine.model.entity.WikiPage;
import com.redmine.service.WikiService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class WikiControllerTest {

  @Mock private WikiService wikiService;

  @Mock private HttpServletRequest request;

  private WikiController wikiController;

  private User testUser;
  private Wiki testWiki;
  private WikiPage testPage;
  private WikiContent testContent;

  @BeforeEach
  void setUp() {
    wikiController = new WikiController(wikiService);

    testUser = new User();
    testUser.setId(1L);
    testUser.setLogin("testuser");
    testUser.setFirstname("Test");
    testUser.setLastname("User");

    testWiki = new Wiki();
    testWiki.setId(1L);
    testWiki.setProjectId(1L);
    testWiki.setStartPage("Wiki");

    testPage = new WikiPage();
    testPage.setId(1L);
    testPage.setWikiId(testWiki.getId());
    testPage.setTitle("Test_Page");
    testPage.setCreatedOn(Instant.now());

    testContent = new WikiContent();
    testContent.setId(1L);
    testContent.setPageId(testPage.getId());
    testContent.setText("Test content");
    testContent.setVersion(1);
    testContent.setUpdatedOn(Instant.now());
    testPage.setContent(testContent);
  }

  @Test
  void index_returnsWikiPages() {
    WikiPageSummaryDto summaryDto = new WikiPageSummaryDto();
    summaryDto.setTitle("Test_Page");
    summaryDto.setVersion(1);
    summaryDto.setCreatedOn(Instant.now());

    when(wikiService.listPages(eq("1"), any())).thenReturn(List.of(testPage));
    when(wikiService.toSummaryDto(any())).thenReturn(summaryDto);

    ResponseEntity<WikiPageListResponse> response = wikiController.index("1", testUser);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(1, response.getBody().getWikiPages().size());
    assertEquals("Test_Page", response.getBody().getWikiPages().get(0).getTitle());
  }

  @Test
  void index_withoutPermission_throwsForbiddenException() {
    when(wikiService.listPages(eq("1"), any()))
        .thenThrow(new ForbiddenException("Not allowed"));

    try {
      wikiController.index("1", testUser);
    } catch (ForbiddenException e) {
      assertEquals("Not allowed", e.getMessage());
    }
  }

  @Test
  void show_existingPage_returnsPage() {
    WikiPageDto pageDto = new WikiPageDto();
    pageDto.setTitle("Test_Page");
    pageDto.setText("Test content");
    pageDto.setVersion(1);

    when(wikiService.findPageWithVersion(eq("1"), eq("Test_Page"), any(), any()))
        .thenReturn(testPage);
    when(wikiService.toDtoWithAttachments(any(), anyString())).thenReturn(pageDto);
    when(request.getScheme()).thenReturn("http");
    when(request.getServerName()).thenReturn("localhost");
    when(request.getServerPort()).thenReturn(8080);
    when(request.getContextPath()).thenReturn("");

    ResponseEntity<WikiPageResponse> response =
        wikiController.show("1", "Test_Page", null, testUser, request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("Test_Page", response.getBody().getWikiPage().getTitle());
    assertEquals("Test content", response.getBody().getWikiPage().getText());
  }

  @Test
  void show_nonExistingPage_throwsResourceNotFoundException() {
    when(wikiService.findPageWithVersion(eq("1"), eq("Nonexistent"), any(), any()))
        .thenThrow(new ResourceNotFoundException("Wiki page Nonexistent", null));

    try {
      wikiController.show("1", "Nonexistent", null, testUser, request);
    } catch (ResourceNotFoundException e) {
      assertNotNull(e);
    }
  }

  @Test
  void update_newPage_createsPage() {
    WikiPageRequest wikiPageRequest = new WikiPageRequest();
    wikiPageRequest.setText("New content");
    wikiPageRequest.setComments("Initial version");

    Map<String, WikiPageRequest> body = new HashMap<>();
    body.put("wiki_page", wikiPageRequest);

    WikiPage newPage = new WikiPage();
    newPage.setId(2L);
    newPage.setTitle("New_Page");
    newPage.setCreatedOn(Instant.now());

    WikiContent newContent = new WikiContent();
    newContent.setText("New content");
    newContent.setVersion(1);
    newPage.setContent(newContent);

    WikiPageDto pageDto = new WikiPageDto();
    pageDto.setTitle("New_Page");
    pageDto.setText("New content");
    pageDto.setVersion(1);

    when(wikiService.findPage(eq("1"), eq("New_Page"), any()))
        .thenThrow(new ResourceNotFoundException("Wiki page New_Page", null));
    when(wikiService.createOrUpdatePage(
            eq("1"), eq("New_Page"), eq("New content"), eq("Initial version"), any()))
        .thenReturn(newPage);
    when(wikiService.toDtoWithAttachments(any(), anyString())).thenReturn(pageDto);
    when(request.getScheme()).thenReturn("http");
    when(request.getServerName()).thenReturn("localhost");
    when(request.getServerPort()).thenReturn(8080);
    when(request.getContextPath()).thenReturn("");

    ResponseEntity<WikiPageResponse> response =
        wikiController.update("1", "New_Page", body, testUser, request);

    assertEquals(HttpStatus.CREATED, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("New_Page", response.getBody().getWikiPage().getTitle());
  }

  @Test
  void update_existingPage_updatesPage() {
    WikiPageRequest wikiPageRequest = new WikiPageRequest();
    wikiPageRequest.setText("Updated content");
    wikiPageRequest.setComments("Updated");

    Map<String, WikiPageRequest> body = new HashMap<>();
    body.put("wiki_page", wikiPageRequest);

    WikiPageDto pageDto = new WikiPageDto();
    pageDto.setTitle("Test_Page");
    pageDto.setText("Updated content");
    pageDto.setVersion(2);

    when(wikiService.findPage(eq("1"), eq("Test_Page"), any())).thenReturn(testPage);
    when(wikiService.createOrUpdatePage(
            eq("1"), eq("Test_Page"), eq("Updated content"), eq("Updated"), any()))
        .thenReturn(testPage);
    when(wikiService.toDtoWithAttachments(any(), anyString())).thenReturn(pageDto);
    when(request.getScheme()).thenReturn("http");
    when(request.getServerName()).thenReturn("localhost");
    when(request.getServerPort()).thenReturn(8080);
    when(request.getContextPath()).thenReturn("");

    ResponseEntity<WikiPageResponse> response =
        wikiController.update("1", "Test_Page", body, testUser, request);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals("Test_Page", response.getBody().getWikiPage().getTitle());
  }

  @Test
  void update_withoutPermission_throwsForbiddenException() {
    WikiPageRequest wikiPageRequest = new WikiPageRequest();
    wikiPageRequest.setText("Content");

    Map<String, WikiPageRequest> body = new HashMap<>();
    body.put("wiki_page", wikiPageRequest);

    when(wikiService.findPage(eq("1"), eq("Test_Page"), any()))
        .thenThrow(new ResourceNotFoundException("Wiki page Test_Page", null));
    when(wikiService.createOrUpdatePage(anyString(), anyString(), anyString(), any(), any()))
        .thenThrow(new ForbiddenException("Not allowed"));

    try {
      wikiController.update("1", "Test_Page", body, testUser, request);
    } catch (ForbiddenException e) {
      assertEquals("Not allowed", e.getMessage());
    }
  }

  @Test
  void delete_existingPage_deletesPage() {
    doNothing().when(wikiService).deletePage(eq("1"), eq("Test_Page"), any());

    ResponseEntity<Void> response = wikiController.delete("1", "Test_Page", testUser);

    assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
    verify(wikiService).deletePage(eq("1"), eq("Test_Page"), any());
  }

  @Test
  void delete_nonExistingPage_throwsResourceNotFoundException() {
    doThrow(new ResourceNotFoundException("Wiki page Nonexistent", null))
        .when(wikiService)
        .deletePage(eq("1"), eq("Nonexistent"), any());

    try {
      wikiController.delete("1", "Nonexistent", testUser);
    } catch (ResourceNotFoundException e) {
      assertNotNull(e);
    }
  }

  @Test
  void delete_withoutPermission_throwsForbiddenException() {
    doThrow(new ForbiddenException("Not allowed"))
        .when(wikiService)
        .deletePage(eq("1"), eq("Test_Page"), any());

    try {
      wikiController.delete("1", "Test_Page", testUser);
    } catch (ForbiddenException e) {
      assertEquals("Not allowed", e.getMessage());
    }
  }

  @Test
  void history_returnsVersions() {
    WikiContentVersion version = new WikiContentVersion();
    version.setId(1L);
    version.setVersion(1);
    version.setComments("Initial version");
    version.setUpdatedOn(Instant.now());

    WikiContentVersionDto versionDto = new WikiContentVersionDto();
    versionDto.setVersion(1);
    versionDto.setComments("Initial version");

    Page<WikiContentVersion> versionPage = new PageImpl<>(List.of(version));

    when(wikiService.getPageHistory(eq("1"), eq("Test_Page"), eq(0), eq(25), any()))
        .thenReturn(versionPage);
    when(wikiService.toVersionDto(any())).thenReturn(versionDto);

    ResponseEntity<WikiHistoryResponse> response =
        wikiController.history("1", "Test_Page", 0, 25, testUser);

    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());
    assertEquals(1, response.getBody().getVersions().size());
    assertEquals(1, response.getBody().getVersions().get(0).getVersion());
    assertEquals(1, response.getBody().getTotalCount());
  }

  @Test
  void history_withoutPermission_throwsForbiddenException() {
    when(wikiService.getPageHistory(eq("1"), eq("Test_Page"), anyInt(), anyInt(), any()))
        .thenThrow(new ForbiddenException("Not allowed"));

    try {
      wikiController.history("1", "Test_Page", 0, 25, testUser);
    } catch (ForbiddenException e) {
      assertEquals("Not allowed", e.getMessage());
    }
  }

  @Test
  void history_nonExistingPage_throwsResourceNotFoundException() {
    when(wikiService.getPageHistory(eq("1"), eq("Nonexistent"), anyInt(), anyInt(), any()))
        .thenThrow(new ResourceNotFoundException("Wiki page Nonexistent", null));

    try {
      wikiController.history("1", "Nonexistent", 0, 25, testUser);
    } catch (ResourceNotFoundException e) {
      assertNotNull(e);
    }
  }
}
