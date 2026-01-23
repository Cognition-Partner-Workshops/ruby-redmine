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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/time_entries")
public class TimeEntryController {

  private static final Logger log = LoggerFactory.getLogger(TimeEntryController.class);

  private final TimeEntryService timeEntryService;

  public TimeEntryController(TimeEntryService timeEntryService) {
    this.timeEntryService = timeEntryService;
  }

  @GetMapping({".json", ""})
  @Timed(value = "time_entries.list", description = "List time entries")
  public ResponseEntity<TimeEntryListResponse> list(
      @RequestParam(name = "project_id", required = false) Long projectId,
      @RequestParam(name = "user_id", required = false) Long userId,
      @RequestParam(name = "issue_id", required = false) Long issueId,
      @RequestParam(name = "activity_id", required = false) Long activityId,
      @RequestParam(required = false) LocalDate from,
      @RequestParam(required = false) LocalDate to,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "25") int limit,
      @AuthenticationPrincipal User user) {

    log.debug(
        "Listing time entries: projectId={}, userId={}, issueId={}, offset={}, limit={}",
        projectId,
        userId,
        issueId,
        offset,
        limit);

    Page<TimeEntry> page =
        timeEntryService.findWithFilters(
            user, projectId, userId, issueId, activityId, from, to, offset, limit);

    List<TimeEntryDto> dtos =
        page.getContent().stream().map(timeEntryService::toDto).collect(Collectors.toList());

    return ResponseEntity.ok(
        new TimeEntryListResponse(dtos, page.getTotalElements(), offset, limit));
  }

  @GetMapping({"/{id}.json", "/{id}"})
  @Timed(value = "time_entries.show", description = "Show time entry")
  public ResponseEntity<TimeEntryResponse> show(
      @PathVariable Long id, @AuthenticationPrincipal User user) {

    log.debug("Showing time entry: id={}", id);

    TimeEntry entry = timeEntryService.findById(id, user);
    return ResponseEntity.ok(new TimeEntryResponse(timeEntryService.toDto(entry)));
  }

  @PostMapping({".json", ""})
  @Timed(value = "time_entries.create", description = "Create time entry")
  public ResponseEntity<TimeEntryResponse> create(
      @Valid @RequestBody Map<String, TimeEntryRequest> body, @AuthenticationPrincipal User user) {

    TimeEntryRequest request = body.get("time_entry");
    if (request == null) {
      request = new TimeEntryRequest();
    }

    log.debug("Creating time entry for user: {}", user.getId());

    TimeEntry entry = timeEntryService.create(request, user);
    TimeEntryDto dto = timeEntryService.toDto(entry);

    return ResponseEntity.created(URI.create("/time_entries/" + entry.getId() + ".json"))
        .body(new TimeEntryResponse(dto));
  }

  @PutMapping({"/{id}.json", "/{id}"})
  @Timed(value = "time_entries.update", description = "Update time entry")
  public ResponseEntity<TimeEntryResponse> update(
      @PathVariable Long id,
      @Valid @RequestBody Map<String, TimeEntryRequest> body,
      @AuthenticationPrincipal User user) {

    TimeEntryRequest request = body.get("time_entry");
    if (request == null) {
      request = new TimeEntryRequest();
    }

    log.debug("Updating time entry: id={}", id);

    TimeEntry entry = timeEntryService.update(id, request, user);
    return ResponseEntity.ok(new TimeEntryResponse(timeEntryService.toDto(entry)));
  }

  @DeleteMapping({"/{id}.json", "/{id}"})
  @Timed(value = "time_entries.delete", description = "Delete time entry")
  public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal User user) {

    log.debug("Deleting time entry: id={}", id);

    timeEntryService.delete(id, user);
    return ResponseEntity.ok().build();
  }
}
