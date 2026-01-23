package com.redmine.controller;

import com.redmine.model.dto.WikiContentVersionDto;
import com.redmine.model.dto.WikiHistoryResponse;
import com.redmine.model.dto.WikiPageDto;
import com.redmine.model.dto.WikiPageListResponse;
import com.redmine.model.dto.WikiPageRequest;
import com.redmine.model.dto.WikiPageResponse;
import com.redmine.model.dto.WikiPageSummaryDto;
import com.redmine.model.entity.User;
import com.redmine.model.entity.WikiContentVersion;
import com.redmine.model.entity.WikiPage;
import com.redmine.service.WikiService;
import io.micrometer.core.annotation.Timed;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects/{projectId}/wiki")
public class WikiController {

  private static final Logger log = LoggerFactory.getLogger(WikiController.class);

  private final WikiService wikiService;

  public WikiController(WikiService wikiService) {
    this.wikiService = wikiService;
  }

  @GetMapping({"/index.json", "/index"})
  @Timed(value = "wiki.index", description = "List wiki pages")
  public ResponseEntity<WikiPageListResponse> index(
      @PathVariable String projectId, @AuthenticationPrincipal User user) {

    log.debug("Listing wiki pages for project: {}", projectId);

    List<WikiPage> pages = wikiService.listPages(projectId, user);
    List<WikiPageSummaryDto> dtos =
        pages.stream().map(wikiService::toSummaryDto).collect(Collectors.toList());

    return ResponseEntity.ok(new WikiPageListResponse(dtos));
  }

  @GetMapping({"/{title}.json", "/{title}"})
  @Timed(value = "wiki.show", description = "Show wiki page")
  public ResponseEntity<WikiPageResponse> show(
      @PathVariable String projectId,
      @PathVariable String title,
      @RequestParam(required = false) Integer version,
      @AuthenticationPrincipal User user,
      HttpServletRequest request) {

    log.debug("Showing wiki page '{}' for project: {}", title, projectId);

    WikiPage page = wikiService.findPageWithVersion(projectId, title, version, user);
    String baseUrl = getBaseUrl(request);
    WikiPageDto dto = wikiService.toDtoWithAttachments(page, baseUrl);

    return ResponseEntity.ok(new WikiPageResponse(dto));
  }

  @PutMapping({"/{title}.json", "/{title}"})
  @Timed(value = "wiki.update", description = "Create or update wiki page")
  public ResponseEntity<WikiPageResponse> update(
      @PathVariable String projectId,
      @PathVariable String title,
      @RequestBody Map<String, WikiPageRequest> body,
      @AuthenticationPrincipal User user,
      HttpServletRequest request) {

    WikiPageRequest wikiPageRequest = body.get("wiki_page");
    if (wikiPageRequest == null) {
      wikiPageRequest = new WikiPageRequest();
    }

    log.debug("Creating/updating wiki page '{}' for project: {}", title, projectId);

    boolean isNew = isNewPage(projectId, title, user);

    WikiPage page =
        wikiService.createOrUpdatePage(
            projectId, title, wikiPageRequest.getText(), wikiPageRequest.getComments(), user);

    String baseUrl = getBaseUrl(request);
    WikiPageDto dto = wikiService.toDtoWithAttachments(page, baseUrl);

    if (isNew) {
      return ResponseEntity.created(
              URI.create("/projects/" + projectId + "/wiki/" + page.getTitle() + ".json"))
          .body(new WikiPageResponse(dto));
    } else {
      return ResponseEntity.ok(new WikiPageResponse(dto));
    }
  }

  @DeleteMapping({"/{title}.json", "/{title}"})
  @Timed(value = "wiki.delete", description = "Delete wiki page")
  public ResponseEntity<Void> delete(
      @PathVariable String projectId,
      @PathVariable String title,
      @AuthenticationPrincipal User user) {

    log.debug("Deleting wiki page '{}' for project: {}", title, projectId);

    wikiService.deletePage(projectId, title, user);
    return ResponseEntity.noContent().build();
  }

  @GetMapping({"/{title}/history.json", "/{title}/history"})
  @Timed(value = "wiki.history", description = "Show wiki page history")
  public ResponseEntity<WikiHistoryResponse> history(
      @PathVariable String projectId,
      @PathVariable String title,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "25") int limit,
      @AuthenticationPrincipal User user) {

    log.debug("Showing history for wiki page '{}' in project: {}", title, projectId);

    Page<WikiContentVersion> versionsPage =
        wikiService.getPageHistory(projectId, title, offset, limit, user);

    List<WikiContentVersionDto> versionDtos =
        versionsPage.getContent().stream()
            .map(wikiService::toVersionDto)
            .collect(Collectors.toList());

    return ResponseEntity.ok(
        new WikiHistoryResponse(versionDtos, versionsPage.getTotalElements(), offset, limit));
  }

  private boolean isNewPage(String projectId, String title, User user) {
    try {
      wikiService.findPage(projectId, title, user);
      return false;
    } catch (Exception e) {
      return true;
    }
  }

  private String getBaseUrl(HttpServletRequest request) {
    String scheme = request.getScheme();
    String serverName = request.getServerName();
    int serverPort = request.getServerPort();
    String contextPath = request.getContextPath();

    StringBuilder url = new StringBuilder();
    url.append(scheme).append("://").append(serverName);

    if ((scheme.equals("http") && serverPort != 80)
        || (scheme.equals("https") && serverPort != 443)) {
      url.append(":").append(serverPort);
    }

    url.append(contextPath);
    return url.toString();
  }
}
