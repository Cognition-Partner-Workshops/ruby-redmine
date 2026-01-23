package com.redmine.service;

import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.exception.ValidationException;
import com.redmine.model.dto.AttachmentDto;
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
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WikiService {

  private static final Logger log = LoggerFactory.getLogger(WikiService.class);

  public static final String PERMISSION_VIEW_WIKI_PAGES = "view_wiki_pages";
  public static final String PERMISSION_EDIT_WIKI_PAGES = "edit_wiki_pages";
  public static final String PERMISSION_DELETE_WIKI_PAGES = "delete_wiki_pages";
  public static final String PERMISSION_VIEW_WIKI_EDITS = "view_wiki_edits";
  public static final String PERMISSION_PROTECT_WIKI_PAGES = "protect_wiki_pages";

  private final WikiRepository wikiRepository;
  private final WikiPageRepository wikiPageRepository;
  private final WikiContentRepository wikiContentRepository;
  private final WikiContentVersionRepository wikiContentVersionRepository;
  private final ProjectRepository projectRepository;
  private final AttachmentRepository attachmentRepository;
  private final AttachmentService attachmentService;
  private final AuthorizationService authorizationService;

  public WikiService(
      WikiRepository wikiRepository,
      WikiPageRepository wikiPageRepository,
      WikiContentRepository wikiContentRepository,
      WikiContentVersionRepository wikiContentVersionRepository,
      ProjectRepository projectRepository,
      AttachmentRepository attachmentRepository,
      AttachmentService attachmentService,
      AuthorizationService authorizationService) {
    this.wikiRepository = wikiRepository;
    this.wikiPageRepository = wikiPageRepository;
    this.wikiContentRepository = wikiContentRepository;
    this.wikiContentVersionRepository = wikiContentVersionRepository;
    this.projectRepository = projectRepository;
    this.attachmentRepository = attachmentRepository;
    this.attachmentService = attachmentService;
    this.authorizationService = authorizationService;
  }

  @Transactional(readOnly = true)
  public Wiki findWikiByProjectId(Long projectId) {
    return wikiRepository
        .findByProjectId(projectId)
        .orElseThrow(() -> new ResourceNotFoundException("Wiki for project", projectId));
  }

  @Transactional(readOnly = true)
  public Wiki findWikiByProjectIdentifier(String projectIdentifier) {
    return wikiRepository
        .findByProjectIdentifier(projectIdentifier)
        .orElseThrow(
            () -> new ResourceNotFoundException("Wiki for project " + projectIdentifier, null));
  }

  @Transactional(readOnly = true)
  public Project findProject(String projectIdOrIdentifier) {
    try {
      Long projectId = Long.parseLong(projectIdOrIdentifier);
      return projectRepository
          .findById(projectId)
          .orElseThrow(() -> new ResourceNotFoundException("Project", projectId));
    } catch (NumberFormatException e) {
      return projectRepository
          .findByIdentifier(projectIdOrIdentifier)
          .orElseThrow(
              () -> new ResourceNotFoundException("Project " + projectIdOrIdentifier, null));
    }
  }

  @Transactional(readOnly = true)
  public List<WikiPage> listPages(String projectIdOrIdentifier, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkViewPermission(user, project);

    Wiki wiki = findWikiByProjectId(project.getId());
    return wikiPageRepository.findByWikiIdWithContentAndParent(wiki.getId());
  }

  @Transactional(readOnly = true)
  public WikiPage findPage(String projectIdOrIdentifier, String title, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkViewPermission(user, project);

    Wiki wiki = findWikiByProjectId(project.getId());
    String normalizedTitle = Wiki.titleize(title);

    return wikiPageRepository
        .findByWikiIdAndTitleIgnoreCase(wiki.getId(), normalizedTitle)
        .orElseThrow(() -> new ResourceNotFoundException("Wiki page " + title, null));
  }

  @Transactional(readOnly = true)
  public WikiPage findPageWithVersion(
      String projectIdOrIdentifier, String title, Integer version, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkViewPermission(user, project);

    if (version != null) {
      checkViewEditsPermission(user, project);
    }

    Wiki wiki = findWikiByProjectId(project.getId());
    String normalizedTitle = Wiki.titleize(title);

    return wikiPageRepository
        .findByWikiIdAndTitleIgnoreCase(wiki.getId(), normalizedTitle)
        .orElseThrow(() -> new ResourceNotFoundException("Wiki page " + title, null));
  }

  @Transactional
  public WikiPage createOrUpdatePage(
      String projectIdOrIdentifier, String title, String text, String comments, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkEditPermission(user, project);

    Wiki wiki = findWikiByProjectId(project.getId());
    String normalizedTitle = Wiki.titleize(title);

    Optional<WikiPage> existingPage =
        wikiPageRepository.findByWikiIdAndTitleIgnoreCase(wiki.getId(), normalizedTitle);

    WikiPage page;
    boolean isNewPage = existingPage.isEmpty();

    if (isNewPage) {
      page = new WikiPage();
      page.setWikiId(wiki.getId());
      page.setTitle(normalizedTitle);
      page.setCreatedOn(Instant.now());
      page = wikiPageRepository.save(page);

      WikiContent content = new WikiContent();
      content.setPageId(page.getId());
      content.setText(text);
      content.setComments(comments);
      content.setAuthorId(user.getId());
      content.setVersion(1);
      content.setUpdatedOn(Instant.now());
      content = wikiContentRepository.save(content);

      createVersion(content, page, user);

      page.setContent(content);
      log.info(
          "Created wiki page '{}' in project {} by user {}",
          normalizedTitle,
          project.getId(),
          user.getId());
    } else {
      page = existingPage.get();

      if (!page.isEditableBy(user)) {
        throw new ForbiddenException("You are not allowed to edit this protected page");
      }

      WikiContent content = page.getContent();
      if (content == null) {
        content = new WikiContent();
        content.setPageId(page.getId());
        content.setVersion(0);
      }

      content.incrementVersion();
      content.setText(text);
      content.setComments(comments);
      content.setAuthorId(user.getId());
      content.setUpdatedOn(Instant.now());
      content = wikiContentRepository.save(content);

      createVersion(content, page, user);

      page.setContent(content);
      log.info(
          "Updated wiki page '{}' in project {} by user {}",
          normalizedTitle,
          project.getId(),
          user.getId());
    }

    return page;
  }

  private void createVersion(WikiContent content, WikiPage page, User user) {
    WikiContentVersion version = new WikiContentVersion();
    version.setWikiContentId(content.getId());
    version.setPageId(page.getId());
    version.setAuthorId(user.getId());
    version.setText(content.getText());
    version.setComments(content.getComments());
    version.setVersion(content.getVersion());
    version.setUpdatedOn(content.getUpdatedOn());
    wikiContentVersionRepository.save(version);
  }

  @Transactional
  public void deletePage(String projectIdOrIdentifier, String title, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkDeletePermission(user, project);

    Wiki wiki = findWikiByProjectId(project.getId());
    String normalizedTitle = Wiki.titleize(title);

    WikiPage page =
        wikiPageRepository
            .findByWikiIdAndTitleIgnoreCase(wiki.getId(), normalizedTitle)
            .orElseThrow(() -> new ResourceNotFoundException("Wiki page " + title, null));

    if (!page.isEditableBy(user)) {
      throw new ForbiddenException("You are not allowed to delete this protected page");
    }

    List<WikiPage> children = wikiPageRepository.findByParentId(page.getId());
    for (WikiPage child : children) {
      child.setParentId(null);
      wikiPageRepository.save(child);
    }

    if (page.getContent() != null) {
      wikiContentVersionRepository.deleteByWikiContentId(page.getContent().getId());
      wikiContentRepository.deleteByPageId(page.getId());
    }

    List<Attachment> attachments =
        attachmentRepository.findByContainerIdAndContainerType(page.getId(), "WikiPage");
    for (Attachment attachment : attachments) {
      attachmentService.delete(attachment.getId(), user);
    }

    wikiPageRepository.delete(page);
    log.info(
        "Deleted wiki page '{}' in project {} by user {}",
        normalizedTitle,
        project.getId(),
        user.getId());
  }

  @Transactional(readOnly = true)
  public Page<WikiContentVersion> getPageHistory(
      String projectIdOrIdentifier, String title, int offset, int limit, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkViewPermission(user, project);
    checkViewEditsPermission(user, project);

    Wiki wiki = findWikiByProjectId(project.getId());
    String normalizedTitle = Wiki.titleize(title);

    WikiPage page =
        wikiPageRepository
            .findByWikiIdAndTitleIgnoreCase(wiki.getId(), normalizedTitle)
            .orElseThrow(() -> new ResourceNotFoundException("Wiki page " + title, null));

    if (page.getContent() == null) {
      throw new ResourceNotFoundException("Wiki page content for " + title, null);
    }

    int pageNumber = offset / limit;
    Pageable pageable = PageRequest.of(pageNumber, limit);
    return wikiContentVersionRepository.findByPageIdOrderByVersionDesc(page.getId(), pageable);
  }

  @Transactional(readOnly = true)
  public List<WikiContentVersion> getPageHistoryList(
      String projectIdOrIdentifier, String title, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkViewPermission(user, project);
    checkViewEditsPermission(user, project);

    Wiki wiki = findWikiByProjectId(project.getId());
    String normalizedTitle = Wiki.titleize(title);

    WikiPage page =
        wikiPageRepository
            .findByWikiIdAndTitleIgnoreCase(wiki.getId(), normalizedTitle)
            .orElseThrow(() -> new ResourceNotFoundException("Wiki page " + title, null));

    return wikiContentVersionRepository.findByPageIdWithAuthorOrderByVersionDesc(page.getId());
  }

  @Transactional(readOnly = true)
  public List<Attachment> getPageAttachments(
      String projectIdOrIdentifier, String title, User user) {
    Project project = findProject(projectIdOrIdentifier);
    checkViewPermission(user, project);

    Wiki wiki = findWikiByProjectId(project.getId());
    String normalizedTitle = Wiki.titleize(title);

    WikiPage page =
        wikiPageRepository
            .findByWikiIdAndTitleIgnoreCase(wiki.getId(), normalizedTitle)
            .orElseThrow(() -> new ResourceNotFoundException("Wiki page " + title, null));

    return attachmentRepository.findByContainerIdAndContainerType(page.getId(), "WikiPage");
  }

  private void checkViewPermission(User user, Project project) {
    if (!authorizationService.hasPermission(user, project, PERMISSION_VIEW_WIKI_PAGES)) {
      throw new ForbiddenException("You are not allowed to view wiki pages in this project");
    }
  }

  private void checkEditPermission(User user, Project project) {
    if (!authorizationService.hasPermission(user, project, PERMISSION_EDIT_WIKI_PAGES)) {
      throw new ForbiddenException("You are not allowed to edit wiki pages in this project");
    }
  }

  private void checkDeletePermission(User user, Project project) {
    if (!authorizationService.hasPermission(user, project, PERMISSION_DELETE_WIKI_PAGES)) {
      throw new ForbiddenException("You are not allowed to delete wiki pages in this project");
    }
  }

  private void checkViewEditsPermission(User user, Project project) {
    if (!authorizationService.hasPermission(user, project, PERMISSION_VIEW_WIKI_EDITS)) {
      throw new ForbiddenException("You are not allowed to view wiki edits in this project");
    }
  }

  public WikiPageDto toDto(WikiPage page, boolean includeText, String requestBaseUrl) {
    WikiPageDto dto = new WikiPageDto();
    dto.setTitle(page.getTitle());
    dto.setCreatedOn(page.getCreatedOn());

    if (page.getParent() != null) {
      dto.setParent(new WikiPageDto.ParentRef(page.getParent().getTitle()));
    }

    WikiContent content = page.getContent();
    if (content != null) {
      if (includeText) {
        dto.setText(content.getText());
      }
      dto.setVersion(content.getVersion());
      dto.setComments(content.getComments());
      dto.setUpdatedOn(content.getUpdatedOn());

      if (content.getAuthor() != null) {
        dto.setAuthor(
            new WikiPageDto.AuthorRef(
                content.getAuthor().getId(), content.getAuthor().getFullName()));
      } else if (content.getAuthorId() != null) {
        dto.setAuthor(new WikiPageDto.AuthorRef(content.getAuthorId(), null));
      }
    }

    Project project = page.getProject();
    if (project != null) {
      dto.setProject(new WikiPageDto.ProjectRef(project.getId(), project.getName()));
    }

    return dto;
  }

  public WikiPageDto toDtoWithAttachments(WikiPage page, String requestBaseUrl) {
    WikiPageDto dto = toDto(page, true, requestBaseUrl);

    List<Attachment> attachments =
        attachmentRepository.findByContainerIdAndContainerType(page.getId(), "WikiPage");
    if (!attachments.isEmpty()) {
      List<AttachmentDto> attachmentDtos =
          attachments.stream()
              .map(a -> attachmentService.toDto(a, requestBaseUrl))
              .collect(Collectors.toList());
      dto.setAttachments(attachmentDtos);
    }

    return dto;
  }

  public WikiPageSummaryDto toSummaryDto(WikiPage page) {
    WikiPageSummaryDto dto = new WikiPageSummaryDto();
    dto.setTitle(page.getTitle());
    dto.setCreatedOn(page.getCreatedOn());

    if (page.getParent() != null) {
      dto.setParent(new WikiPageSummaryDto.ParentRef(page.getParent().getTitle()));
    }

    WikiContent content = page.getContent();
    if (content != null) {
      dto.setVersion(content.getVersion());
      dto.setUpdatedOn(content.getUpdatedOn());
    }

    return dto;
  }

  public WikiContentVersionDto toVersionDto(WikiContentVersion version) {
    WikiContentVersionDto dto = new WikiContentVersionDto();
    dto.setVersion(version.getVersion());
    dto.setComments(version.getComments());
    dto.setUpdatedOn(version.getUpdatedOn());

    if (version.getAuthor() != null) {
      dto.setAuthor(
          new WikiContentVersionDto.AuthorRef(
              version.getAuthor().getId(), version.getAuthor().getFullName()));
    } else if (version.getAuthorId() != null) {
      dto.setAuthor(new WikiContentVersionDto.AuthorRef(version.getAuthorId(), null));
    }

    return dto;
  }
}
