package com.redmine.controller;

import com.redmine.model.dto.TimeEntryDto;
import com.redmine.model.dto.TimeEntryListResponse;
import com.redmine.model.dto.TimeEntryRequest;
import com.redmine.model.dto.TimeEntryResponse;
import com.redmine.model.entity.TimeEntry;
import com.redmine.model.entity.User;
import com.redmine.service.TimeEntryService;
import io.micrometer.core.annotation.Timed;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects/{projectId}/time_entries")
public class ProjectTimeEntryController {

  private static final Logger log = LoggerFactory.getLogger(ProjectTimeEntryController.class);

  private final TimeEntryService timeEntryService;

  public ProjectTimeEntryController(TimeEntryService timeEntryService) {
    this.timeEntryService = timeEntryService;
  }

  @GetMapping({".json", ""})
  @Timed(value = "time_entries.list_by_project", description = "List time entries for project")
  public ResponseEntity<TimeEntryListResponse> list(
      @PathVariable Long projectId,
      @RequestParam(name = "user_id", required = false) Long userId,
      @RequestParam(name = "issue_id", required = false) Long issueId,
      @RequestParam(name = "activity_id", required = false) Long activityId,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "25") int limit,
      @AuthenticationPrincipal User user) {

    log.debug(
        "Listing time entries for project: projectId={}, userId={}, offset={}, limit={}",
        projectId,
        userId,
        offset,
        limit);

    Page<TimeEntry> page =
        timeEntryService.findByProjectId(
            projectId, user, userId, issueId, activityId, from, to, offset, limit);

    List<TimeEntryDto> dtos =
        page.getContent().stream().map(timeEntryService::toDto).collect(Collectors.toList());

    return ResponseEntity.ok(
        new TimeEntryListResponse(dtos, page.getTotalElements(), offset, limit));
  }

  @PostMapping({".json", ""})
  @Timed(value = "time_entries.create_for_project", description = "Create time entry for project")
  public ResponseEntity<TimeEntryResponse> create(
      @PathVariable Long projectId,
      @Valid @RequestBody Map<String, TimeEntryRequest> body,
      @AuthenticationPrincipal User user) {

    TimeEntryRequest request = body.get("time_entry");
    if (request == null) {
      request = new TimeEntryRequest();
    }

    log.debug("Creating time entry for project: projectId={}, user={}", projectId, user.getId());

    TimeEntry entry = timeEntryService.createForProject(projectId, request, user);
    TimeEntryDto dto = timeEntryService.toDto(entry);

    return ResponseEntity.created(URI.create("/time_entries/" + entry.getId() + ".json"))
        .body(new TimeEntryResponse(dto));
  }
}
