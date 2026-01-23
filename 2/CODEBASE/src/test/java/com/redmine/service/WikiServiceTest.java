package com.redmine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.model.dto.WikiContentVersionDto;
import com.redmine.model.dto.WikiPageDto;
import com.redmine.model.dto.WikiPageSummaryDto;
import com.redmine.model.entity.Attachment;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.User;
import com.redmine.model.entity.Wiki;
import com.redmine.model.entity.WikiContent;
import com.redmine.model.entity.WikiContentVersion;
import com.redmine.model.entity.WikiPage;
import com.redmine.repository.AttachmentRepository;
import com.redmine.repository.ProjectRepository;
import com.redmine.repository.WikiContentRepository;
import com.redmine.repository.WikiContentVersionRepository;
import com.redmine.repository.WikiPageRepository;
import com.redmine.repository.WikiRepository;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class WikiServiceTest {

  @Mock private WikiRepository wikiRepository;
  @Mock private WikiPageRepository wikiPageRepository;
  @Mock private WikiContentRepository wikiContentRepository;
  @Mock private WikiContentVersionRepository wikiContentVersionRepository;
  @Mock private ProjectRepository projectRepository;
  @Mock private AttachmentRepository attachmentRepository;
  @Mock private AttachmentService attachmentService;
  @Mock private AuthorizationService authorizationService;

  private WikiService wikiService;

  @BeforeEach
  void setUp() {
    wikiService =
        new WikiService(
            wikiRepository,
            wikiPageRepository,
            wikiContentRepository,
            wikiContentVersionRepository,
            projectRepository,
            attachmentRepository,
            attachmentService,
            authorizationService);
  }

  @Test
  void findWikiByProjectId_existingWiki_returnsWiki() {
    Wiki wiki = createTestWiki();
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));

    Wiki result = wikiService.findWikiByProjectId(1L);

    assertNotNull(result);
    assertEquals(1L, result.getId());
  }

  @Test
  void findWikiByProjectId_nonExistingWiki_throwsException() {
    when(wikiRepository.findByProjectId(999L)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> wikiService.findWikiByProjectId(999L));
  }

  @Test
  void findProject_byId_returnsProject() {
    Project project = createTestProject();
    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));

    Project result = wikiService.findProject("1");

    assertNotNull(result);
    assertEquals(1L, result.getId());
  }

  @Test
  void findProject_byIdentifier_returnsProject() {
    Project project = createTestProject();
    when(projectRepository.findByIdentifier("test-project")).thenReturn(Optional.of(project));

    Project result = wikiService.findProject("test-project");

    assertNotNull(result);
    assertEquals("test-project", result.getIdentifier());
  }

  @Test
  void findProject_nonExisting_throwsException() {
    when(projectRepository.findById(999L)).thenReturn(Optional.empty());

    assertThrows(ResourceNotFoundException.class, () -> wikiService.findProject("999"));
  }

  @Test
  void listPages_withPermission_returnsPages() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdWithContentAndParent(wiki.getId()))
        .thenReturn(List.of(page));

    List<WikiPage> result = wikiService.listPages("1", user);

    assertNotNull(result);
    assertEquals(1, result.size());
    assertEquals("Test_Page", result.get(0).getTitle());
  }

  @Test
  void listPages_withoutPermission_throwsForbiddenException() {
    Project project = createTestProject();
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_PAGES))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> wikiService.listPages("1", user));
  }

  @Test
  void findPage_existingPage_returnsPage() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "Test_Page"))
        .thenReturn(Optional.of(page));

    WikiPage result = wikiService.findPage("1", "Test_Page", user);

    assertNotNull(result);
    assertEquals("Test_Page", result.getTitle());
  }

  @Test
  void findPage_nonExistingPage_throwsException() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "Nonexistent"))
        .thenReturn(Optional.empty());

    assertThrows(
        ResourceNotFoundException.class, () -> wikiService.findPage("1", "Nonexistent", user));
  }

  @Test
  void createOrUpdatePage_newPage_createsPage() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_EDIT_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "New_Page"))
        .thenReturn(Optional.empty());

    WikiPage savedPage = new WikiPage();
    savedPage.setId(1L);
    savedPage.setWikiId(wiki.getId());
    savedPage.setTitle("New_Page");
    savedPage.setCreatedOn(Instant.now());

    WikiContent savedContent = new WikiContent();
    savedContent.setId(1L);
    savedContent.setPageId(1L);
    savedContent.setText("Test content");
    savedContent.setVersion(1);
    savedContent.setUpdatedOn(Instant.now());

    when(wikiPageRepository.save(any(WikiPage.class))).thenReturn(savedPage);
    when(wikiContentRepository.save(any(WikiContent.class))).thenReturn(savedContent);
    when(wikiContentVersionRepository.save(any(WikiContentVersion.class)))
        .thenReturn(new WikiContentVersion());

    WikiPage result =
        wikiService.createOrUpdatePage("1", "New Page", "Test content", "Initial version", user);

    assertNotNull(result);
    verify(wikiPageRepository).save(any(WikiPage.class));
    verify(wikiContentRepository).save(any(WikiContent.class));
    verify(wikiContentVersionRepository).save(any(WikiContentVersion.class));
  }

  @Test
  void createOrUpdatePage_existingPage_updatesPage() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    WikiPage existingPage = createTestWikiPage(wiki);
    WikiContent existingContent = createTestWikiContent(existingPage);
    existingPage.setContent(existingContent);
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_EDIT_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "Test_Page"))
        .thenReturn(Optional.of(existingPage));
    when(wikiContentRepository.save(any(WikiContent.class))).thenReturn(existingContent);
    when(wikiContentVersionRepository.save(any(WikiContentVersion.class)))
        .thenReturn(new WikiContentVersion());

    WikiPage result =
        wikiService.createOrUpdatePage("1", "Test_Page", "Updated content", "Updated", user);

    assertNotNull(result);
    verify(wikiContentRepository).save(any(WikiContent.class));
    verify(wikiContentVersionRepository).save(any(WikiContentVersion.class));
  }

  @Test
  void createOrUpdatePage_withoutPermission_throwsForbiddenException() {
    Project project = createTestProject();
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_EDIT_WIKI_PAGES))
        .thenReturn(false);

    assertThrows(
        ForbiddenException.class,
        () -> wikiService.createOrUpdatePage("1", "Test", "content", "comment", user));
  }

  @Test
  void createOrUpdatePage_protectedPage_nonAdmin_throwsForbiddenException() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    WikiPage protectedPage = createTestWikiPage(wiki);
    protectedPage.setProtectedPage(true);
    WikiContent content = createTestWikiContent(protectedPage);
    protectedPage.setContent(content);
    User user = createTestUser();
    user.setAdmin(false);

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_EDIT_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "Test_Page"))
        .thenReturn(Optional.of(protectedPage));

    assertThrows(
        ForbiddenException.class,
        () -> wikiService.createOrUpdatePage("1", "Test_Page", "content", "comment", user));
  }

  @Test
  void deletePage_existingPage_deletesPage() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    WikiContent content = createTestWikiContent(page);
    page.setContent(content);
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, WikiService.PERMISSION_DELETE_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "Test_Page"))
        .thenReturn(Optional.of(page));
    when(wikiPageRepository.findByParentId(page.getId())).thenReturn(Collections.emptyList());
    when(attachmentRepository.findByContainerIdAndContainerType(page.getId(), "WikiPage"))
        .thenReturn(Collections.emptyList());

    wikiService.deletePage("1", "Test_Page", user);

    verify(wikiContentVersionRepository).deleteByWikiContentId(content.getId());
    verify(wikiContentRepository).deleteByPageId(page.getId());
    verify(wikiPageRepository).delete(page);
  }

  @Test
  void deletePage_withChildren_setsChildrenParentToNull() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    WikiContent content = createTestWikiContent(page);
    page.setContent(content);

    WikiPage childPage = new WikiPage();
    childPage.setId(2L);
    childPage.setParentId(page.getId());

    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, WikiService.PERMISSION_DELETE_WIKI_PAGES))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "Test_Page"))
        .thenReturn(Optional.of(page));
    when(wikiPageRepository.findByParentId(page.getId())).thenReturn(List.of(childPage));
    when(wikiPageRepository.save(childPage)).thenReturn(childPage);
    when(attachmentRepository.findByContainerIdAndContainerType(page.getId(), "WikiPage"))
        .thenReturn(Collections.emptyList());

    wikiService.deletePage("1", "Test_Page", user);

    ArgumentCaptor<WikiPage> captor = ArgumentCaptor.forClass(WikiPage.class);
    verify(wikiPageRepository).save(captor.capture());
    assertEquals(null, captor.getValue().getParentId());
  }

  @Test
  void deletePage_withoutPermission_throwsForbiddenException() {
    Project project = createTestProject();
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(
            user, project, WikiService.PERMISSION_DELETE_WIKI_PAGES))
        .thenReturn(false);

    assertThrows(ForbiddenException.class, () -> wikiService.deletePage("1", "Test_Page", user));
  }

  @Test
  void getPageHistory_returnsVersions() {
    Project project = createTestProject();
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    WikiContent content = createTestWikiContent(page);
    page.setContent(content);
    WikiContentVersion version = createTestWikiContentVersion(content, page);
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_PAGES))
        .thenReturn(true);
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_EDITS))
        .thenReturn(true);
    when(wikiRepository.findByProjectId(1L)).thenReturn(Optional.of(wiki));
    when(wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), "Test_Page"))
        .thenReturn(Optional.of(page));

    Page<WikiContentVersion> versionPage = new PageImpl<>(List.of(version));
    when(wikiContentVersionRepository.findByPageIdOrderByVersionDesc(eq(page.getId()), any()))
        .thenReturn(versionPage);

    Page<WikiContentVersion> result = wikiService.getPageHistory("1", "Test_Page", 0, 25, user);

    assertNotNull(result);
    assertEquals(1, result.getTotalElements());
  }

  @Test
  void getPageHistory_withoutViewEditsPermission_throwsForbiddenException() {
    Project project = createTestProject();
    User user = createTestUser();

    when(projectRepository.findById(1L)).thenReturn(Optional.of(project));
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_PAGES))
        .thenReturn(true);
    when(authorizationService.hasPermission(user, project, WikiService.PERMISSION_VIEW_WIKI_EDITS))
        .thenReturn(false);

    assertThrows(
        ForbiddenException.class, () -> wikiService.getPageHistory("1", "Test_Page", 0, 25, user));
  }

  @Test
  void toDto_convertsPageToDto() {
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    WikiContent content = createTestWikiContent(page);
    page.setContent(content);

    WikiPageDto dto = wikiService.toDto(page, true, "http://localhost:8080");

    assertNotNull(dto);
    assertEquals("Test_Page", dto.getTitle());
    assertEquals("Test content", dto.getText());
    assertEquals(1, dto.getVersion());
  }

  @Test
  void toDto_withoutText_excludesText() {
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    WikiContent content = createTestWikiContent(page);
    page.setContent(content);

    WikiPageDto dto = wikiService.toDto(page, false, "http://localhost:8080");

    assertNotNull(dto);
    assertEquals("Test_Page", dto.getTitle());
    assertEquals(null, dto.getText());
  }

  @Test
  void toSummaryDto_convertsPageToSummaryDto() {
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    WikiContent content = createTestWikiContent(page);
    page.setContent(content);

    WikiPageSummaryDto dto = wikiService.toSummaryDto(page);

    assertNotNull(dto);
    assertEquals("Test_Page", dto.getTitle());
    assertEquals(1, dto.getVersion());
  }

  @Test
  void toVersionDto_convertsVersionToDto() {
    Wiki wiki = createTestWiki();
    WikiPage page = createTestWikiPage(wiki);
    WikiContent content = createTestWikiContent(page);
    WikiContentVersion version = createTestWikiContentVersion(content, page);

    WikiContentVersionDto dto = wikiService.toVersionDto(version);

    assertNotNull(dto);
    assertEquals(1, dto.getVersion());
    assertEquals("Initial version", dto.getComments());
  }

  private Wiki createTestWiki() {
    Wiki wiki = new Wiki();
    wiki.setId(1L);
    wiki.setProjectId(1L);
    wiki.setStartPage("Wiki");
    wiki.setStatus(Wiki.STATUS_ACTIVE);
    return wiki;
  }

  private Project createTestProject() {
    Project project = new Project();
    project.setId(1L);
    project.setName("Test Project");
    project.setIdentifier("test-project");
    project.setStatus(Project.STATUS_ACTIVE);
    return project;
  }

  private WikiPage createTestWikiPage(Wiki wiki) {
    WikiPage page = new WikiPage();
    page.setId(1L);
    page.setWikiId(wiki.getId());
    page.setWiki(wiki);
    page.setTitle("Test_Page");
    page.setCreatedOn(Instant.now());
    page.setProtectedPage(false);
    return page;
  }

  private WikiContent createTestWikiContent(WikiPage page) {
    WikiContent content = new WikiContent();
    content.setId(1L);
    content.setPageId(page.getId());
    content.setPage(page);
    content.setText("Test content");
    content.setComments("Initial version");
    content.setVersion(1);
    content.setAuthorId(1L);
    content.setUpdatedOn(Instant.now());
    return content;
  }

  private WikiContentVersion createTestWikiContentVersion(WikiContent content, WikiPage page) {
    WikiContentVersion version = new WikiContentVersion();
    version.setId(1L);
    version.setWikiContentId(content.getId());
    version.setPageId(page.getId());
    version.setText("Test content");
    version.setComments("Initial version");
    version.setVersion(1);
    version.setAuthorId(1L);
    version.setUpdatedOn(Instant.now());
    return version;
  }

  private User createTestUser() {
    User user = new User();
    user.setId(1L);
    user.setLogin("testuser");
    user.setFirstname("Test");
    user.setLastname("User");
    user.setAdmin(false);
    return user;
  }
}
