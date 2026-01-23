package com.redmine.service;

import com.redmine.event.TimeEntryEvent;
import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.exception.ValidationException;
import com.redmine.model.dto.TimeEntryDto;
import com.redmine.model.dto.TimeEntryRequest;
import com.redmine.model.entity.Enumeration;
import com.redmine.model.entity.Issue;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.TimeEntry;
import com.redmine.model.entity.User;
import com.redmine.repository.EnumerationRepository;
import com.redmine.repository.IssueRepository;
import com.redmine.repository.ProjectRepository;
import com.redmine.repository.TimeEntryRepository;
import com.redmine.security.AuthorizationService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TimeEntryService {

  private static final Logger log = LoggerFactory.getLogger(TimeEntryService.class);

  private final TimeEntryRepository timeEntryRepository;
  private final ProjectRepository projectRepository;
  private final EnumerationRepository enumerationRepository;
  private final IssueRepository issueRepository;
  private final AuthorizationService authorizationService;
  private final ApplicationEventPublisher eventPublisher;

  @Value("${redmine.api.default-limit:25}")
  private int defaultLimit;

  @Value("${redmine.api.max-limit:100}")
  private int maxLimit;

  public TimeEntryService(
      TimeEntryRepository timeEntryRepository,
      ProjectRepository projectRepository,
      EnumerationRepository enumerationRepository,
      IssueRepository issueRepository,
      AuthorizationService authorizationService,
      ApplicationEventPublisher eventPublisher) {
    this.timeEntryRepository = timeEntryRepository;
    this.projectRepository = projectRepository;
    this.enumerationRepository = enumerationRepository;
    this.issueRepository = issueRepository;
    this.authorizationService = authorizationService;
    this.eventPublisher = eventPublisher;
  }

  @Transactional(readOnly = true)
  public Page<TimeEntry> findWithFilters(
      User user,
      Long projectId,
      Long userId,
      Long issueId,
      Long activityId,
      LocalDate fromDate,
      LocalDate toDate,
      int offset,
      int limit) {

    int effectiveLimit = Math.min(limit > 0 ? limit : defaultLimit, maxLimit);
    int page = offset / effectiveLimit;

    Pageable pageable =
        PageRequest.of(page, effectiveLimit, Sort.by(Sort.Direction.DESC, "spentOn", "id"));

    return timeEntryRepository.findWithFilters(
        projectId, userId, issueId, activityId, fromDate, toDate, pageable);
  }

  @Transactional(readOnly = true)
  public TimeEntry findById(Long id, User user) {
    TimeEntry entry =
        timeEntryRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("TimeEntry", id));

    if (!authorizationService.canViewTimeEntry(user, entry)) {
      throw new ForbiddenException("No permission to view this time entry");
    }

    return entry;
  }

  @Transactional
  public TimeEntry create(TimeEntryRequest request, User user) {
    validateRequest(request, user, null);

    TimeEntry entry = new TimeEntry();
    entry.setProjectId(request.getProjectId());
    entry.setIssueId(request.getIssueId());
    entry.setActivityId(request.getActivityId());
    entry.setHours(request.getHours());
    entry.setComments(request.getComments());
    entry.setSpentOn(request.getSpentOn());

    if (request.getUserId() != null && !request.getUserId().equals(user.getId())) {
      Project project =
          projectRepository
              .findById(request.getProjectId())
              .orElseThrow(() -> new ResourceNotFoundException("Project", request.getProjectId()));
      if (!authorizationService.canLogTimeForOthers(user, project)) {
        throw new ForbiddenException("No permission to log time for other users");
      }
      entry.setUserId(request.getUserId());
      entry.setAuthorId(user.getId());
    } else {
      entry.setUserId(user.getId());
      entry.setAuthorId(user.getId());
    }

    TimeEntry saved = timeEntryRepository.save(entry);
    log.info(
        "Created time entry {} for user {} on project {}",
        saved.getId(),
        user.getId(),
        saved.getProjectId());

    publishTimeEntryEvent(saved, TimeEntryEvent.EventType.CREATED);

    return saved;
  }

  @Transactional
  public TimeEntry update(Long id, TimeEntryRequest request, User user) {
    TimeEntry entry =
        timeEntryRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("TimeEntry", id));

    if (!authorizationService.canEditTimeEntry(user, entry)) {
      throw new ForbiddenException("No permission to edit this time entry");
    }

    if (request.getProjectId() != null) {
      entry.setProjectId(request.getProjectId());
    }
    if (request.getIssueId() != null) {
      entry.setIssueId(request.getIssueId());
    }
    if (request.getActivityId() != null) {
      entry.setActivityId(request.getActivityId());
    }
    if (request.getHours() != null) {
      entry.setHours(request.getHours());
    }
    if (request.getComments() != null) {
      entry.setComments(request.getComments());
    }
    if (request.getSpentOn() != null) {
      entry.setSpentOn(request.getSpentOn());
    }

    validateEntry(entry, user, id);

    TimeEntry saved = timeEntryRepository.save(entry);
    log.info("Updated time entry {} by user {}", saved.getId(), user.getId());

    publishTimeEntryEvent(saved, TimeEntryEvent.EventType.UPDATED);

    return saved;
  }

  @Transactional
  public void delete(Long id, User user) {
    TimeEntry entry =
        timeEntryRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("TimeEntry", id));

    if (!authorizationService.canDeleteTimeEntry(user, entry)) {
      throw new ForbiddenException("No permission to delete this time entry");
    }

    TimeEntryDto deletedDto = toDto(entry);
    Long projectId = entry.getProjectId();

    timeEntryRepository.delete(entry);
    log.info("Deleted time entry {} by user {}", id, user.getId());

    publishTimeEntryEvent(deletedDto, projectId, TimeEntryEvent.EventType.DELETED);
  }

  private void validateRequest(TimeEntryRequest request, User user, Long excludeId) {
    List<String> errors = new ArrayList<>();

    if (request.getProjectId() == null) {
      errors.add("Project cannot be blank");
    } else {
      Project project = projectRepository.findById(request.getProjectId()).orElse(null);
      if (project == null) {
        errors.add("Project is invalid");
      } else if (!project.isActive()) {
        errors.add("Project is not active");
      } else if (!authorizationService.canLogTime(user, project)) {
        errors.add("No permission to log time on this project");
      }
    }

    if (request.getActivityId() == null) {
      errors.add("Activity cannot be blank");
    }

    if (request.getHours() == null) {
      errors.add("Hours cannot be blank");
    } else if (request.getHours().compareTo(BigDecimal.ZERO) < 0) {
      errors.add("Hours is invalid");
    } else if (request.getHours().compareTo(new BigDecimal("999")) > 0) {
      errors.add("Hours is invalid");
    }

    if (request.getSpentOn() == null) {
      errors.add("Spent on cannot be blank");
    }

    if (!errors.isEmpty()) {
      throw new ValidationException(errors);
    }
  }

  private void validateEntry(TimeEntry entry, User user, Long excludeId) {
    List<String> errors = new ArrayList<>();

    if (entry.getProjectId() == null) {
      errors.add("Project cannot be blank");
    }

    if (entry.getActivityId() == null) {
      errors.add("Activity cannot be blank");
    }

    if (entry.getHours() == null) {
      errors.add("Hours cannot be blank");
    } else if (entry.getHours().compareTo(BigDecimal.ZERO) < 0) {
      errors.add("Hours is invalid");
    }

    if (entry.getSpentOn() == null) {
      errors.add("Spent on cannot be blank");
    }

    if (!errors.isEmpty()) {
      throw new ValidationException(errors);
    }
  }

  public TimeEntryDto toDto(TimeEntry entry) {
    TimeEntryDto dto = new TimeEntryDto();
    dto.setId(entry.getId());
    dto.setHours(entry.getHours());
    dto.setComments(entry.getComments());
    dto.setSpentOn(entry.getSpentOn());
    dto.setCreatedOn(entry.getCreatedOn());
    dto.setUpdatedOn(entry.getUpdatedOn());

    if (entry.getProject() != null) {
      dto.setProject(
          new TimeEntryDto.ProjectRef(entry.getProject().getId(), entry.getProject().getName()));
    } else if (entry.getProjectId() != null) {
      Project project = projectRepository.findById(entry.getProjectId()).orElse(null);
      String projectName = project != null ? project.getName() : null;
      dto.setProject(new TimeEntryDto.ProjectRef(entry.getProjectId(), projectName));
    }

    if (entry.getIssueId() != null) {
      dto.setIssue(new TimeEntryDto.IssueRef(entry.getIssueId()));
    }

    if (entry.getUser() != null) {
      dto.setUser(new TimeEntryDto.UserRef(entry.getUser().getId(), entry.getUser().getFullName()));
    } else if (entry.getUserId() != null) {
      dto.setUser(new TimeEntryDto.UserRef(entry.getUserId(), null));
    }

    if (entry.getActivityId() != null) {
      Enumeration activity =
          enumerationRepository.findTimeEntryActivityById(entry.getActivityId()).orElse(null);
      String activityName = activity != null ? activity.getName() : null;
      dto.setActivity(new TimeEntryDto.ActivityRef(entry.getActivityId(), activityName));
    }

    return dto;
  }

  private void publishTimeEntryEvent(TimeEntry entry, TimeEntryEvent.EventType eventType) {
    TimeEntryDto dto = toDto(entry);
    publishTimeEntryEvent(dto, entry.getProjectId(), eventType);
  }

  private void publishTimeEntryEvent(
      TimeEntryDto dto, Long projectId, TimeEntryEvent.EventType eventType) {
    String correlationId = UUID.randomUUID().toString();
    TimeEntryEvent event = new TimeEntryEvent(eventType, dto, projectId, correlationId);
    log.debug(
        "Publishing {} event for time entry {} [correlationId={}]",
        eventType.getEventName(),
        dto.getId(),
        correlationId);
    eventPublisher.publishEvent(event);
  }

  @Transactional
  public TimeEntry createForProject(Long projectId, TimeEntryRequest request, User user) {
    if (request.getProjectId() == null) {
      request.setProjectId(projectId);
    }
    return create(request, user);
  }

  @Transactional
  public TimeEntry createForIssue(Long issueId, TimeEntryRequest request, User user) {
    Issue issue =
        issueRepository
            .findById(issueId)
            .orElseThrow(() -> new ResourceNotFoundException("Issue", issueId));

    if (request.getIssueId() == null) {
      request.setIssueId(issueId);
    }
    if (request.getProjectId() == null) {
      request.setProjectId(issue.getProjectId());
    }
    return create(request, user);
  }

  @Transactional(readOnly = true)
  public Page<TimeEntry> findByProjectId(
      Long projectId,
      User user,
      Long userId,
      Long issueId,
      Long activityId,
      LocalDate fromDate,
      LocalDate toDate,
      int offset,
      int limit) {
    return findWithFilters(
        user, projectId, userId, issueId, activityId, fromDate, toDate, offset, limit);
  }
}
