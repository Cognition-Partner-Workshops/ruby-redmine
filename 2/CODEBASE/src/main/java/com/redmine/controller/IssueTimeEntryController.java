package com.redmine.controller;

import com.redmine.model.dto.TimeEntryDto;
import com.redmine.model.dto.TimeEntryRequest;
import com.redmine.model.dto.TimeEntryResponse;
import com.redmine.model.entity.TimeEntry;
import com.redmine.model.entity.User;
import com.redmine.service.TimeEntryService;
import io.micrometer.core.annotation.Timed;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/issues/{issueId}/time_entries")
public class IssueTimeEntryController {

  private static final Logger log = LoggerFactory.getLogger(IssueTimeEntryController.class);

  private final TimeEntryService timeEntryService;

  public IssueTimeEntryController(TimeEntryService timeEntryService) {
    this.timeEntryService = timeEntryService;
  }

  @PostMapping({".json", ""})
  @Timed(value = "time_entries.create_for_issue", description = "Create time entry for issue")
  public ResponseEntity<TimeEntryResponse> create(
      @PathVariable Long issueId,
      @Valid @RequestBody Map<String, TimeEntryRequest> body,
      @AuthenticationPrincipal User user) {

    TimeEntryRequest request = body.get("time_entry");
    if (request == null) {
      request = new TimeEntryRequest();
    }

    log.debug("Creating time entry for issue: issueId={}, user={}", issueId, user.getId());

    TimeEntry entry = timeEntryService.createForIssue(issueId, request, user);
    TimeEntryDto dto = timeEntryService.toDto(entry);

    return ResponseEntity.created(URI.create("/time_entries/" + entry.getId() + ".json"))
        .body(new TimeEntryResponse(dto));
  }
}
