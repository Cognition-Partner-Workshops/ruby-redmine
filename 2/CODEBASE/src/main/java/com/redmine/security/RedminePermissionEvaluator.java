package com.redmine.security;

import com.redmine.model.entity.Project;
import com.redmine.model.entity.TimeEntry;
import com.redmine.model.entity.User;
import com.redmine.repository.ProjectRepository;
import com.redmine.repository.TimeEntryRepository;
import com.redmine.repository.UserRepository;
import java.io.Serializable;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.PermissionEvaluator;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class RedminePermissionEvaluator implements PermissionEvaluator {

  private static final Logger log = LoggerFactory.getLogger(RedminePermissionEvaluator.class);

  private final AuthorizationService authorizationService;
  private final UserRepository userRepository;
  private final ProjectRepository projectRepository;
  private final TimeEntryRepository timeEntryRepository;

  public RedminePermissionEvaluator(
      AuthorizationService authorizationService,
      UserRepository userRepository,
      ProjectRepository projectRepository,
      TimeEntryRepository timeEntryRepository) {
    this.authorizationService = authorizationService;
    this.userRepository = userRepository;
    this.projectRepository = projectRepository;
    this.timeEntryRepository = timeEntryRepository;
  }

  @Override
  public boolean hasPermission(
      Authentication authentication, Object targetDomainObject, Object permission) {
    if (authentication == null || permission == null) {
      return false;
    }

    String permissionString = permission.toString();
    User user = getCurrentUser(authentication);

    if (targetDomainObject == null) {
      return authorizationService.hasPermission(user, null, permissionString);
    }

    if (targetDomainObject instanceof Project) {
      return authorizationService.hasPermission(
          user, (Project) targetDomainObject, permissionString);
    }

    if (targetDomainObject instanceof TimeEntry) {
      return evaluateTimeEntryPermission(user, (TimeEntry) targetDomainObject, permissionString);
    }

    log.warn(
        "Unknown target domain object type: {}", targetDomainObject.getClass().getSimpleName());
    return false;
  }

  @Override
  public boolean hasPermission(
      Authentication authentication, Serializable targetId, String targetType, Object permission) {
    if (authentication == null || targetId == null || targetType == null || permission == null) {
      return false;
    }

    String permissionString = permission.toString();
    User user = getCurrentUser(authentication);
    Long id = convertToLong(targetId);

    if (id == null) {
      log.warn("Could not convert targetId to Long: {}", targetId);
      return false;
    }

    switch (targetType.toLowerCase()) {
      case "project":
        return evaluateProjectPermission(user, id, permissionString);
      case "timeentry":
      case "time_entry":
        return evaluateTimeEntryPermissionById(user, id, permissionString);
      default:
        log.warn("Unknown target type: {}", targetType);
        return false;
    }
  }

  private User getCurrentUser(Authentication authentication) {
    if (authentication == null || authentication.getPrincipal() == null) {
      return null;
    }

    Object principal = authentication.getPrincipal();

    if (principal instanceof User) {
      return (User) principal;
    }

    if (principal instanceof String) {
      String username = (String) principal;
      if ("anonymousUser".equals(username)) {
        return null;
      }
      return userRepository.findByLogin(username).orElse(null);
    }

    if (principal instanceof org.springframework.security.core.userdetails.UserDetails) {
      String username =
          ((org.springframework.security.core.userdetails.UserDetails) principal).getUsername();
      return userRepository.findByLogin(username).orElse(null);
    }

    return null;
  }

  private Long convertToLong(Serializable id) {
    if (id instanceof Long) {
      return (Long) id;
    }
    if (id instanceof Integer) {
      return ((Integer) id).longValue();
    }
    if (id instanceof String) {
      try {
        return Long.parseLong((String) id);
      } catch (NumberFormatException e) {
        return null;
      }
    }
    return null;
  }

  private boolean evaluateTimeEntryPermission(User user, TimeEntry entry, String permission) {
    switch (permission) {
      case AuthorizationService.PERMISSION_VIEW_TIME_ENTRIES:
        return authorizationService.canViewTimeEntry(user, entry);
      case AuthorizationService.PERMISSION_EDIT_TIME_ENTRIES:
      case AuthorizationService.PERMISSION_EDIT_OWN_TIME_ENTRIES:
        return authorizationService.canEditTimeEntry(user, entry);
      case AuthorizationService.PERMISSION_LOG_TIME:
        return authorizationService.canLogTime(user, entry.getProject());
      case AuthorizationService.PERMISSION_LOG_TIME_FOR_OTHER_USERS:
        return authorizationService.canLogTimeForOthers(user, entry.getProject());
      default:
        return authorizationService.hasPermission(user, entry.getProject(), permission);
    }
  }

  private boolean evaluateProjectPermission(User user, Long projectId, String permission) {
    Optional<Project> projectOpt = projectRepository.findById(projectId);
    if (projectOpt.isEmpty()) {
      log.debug("Project not found with id: {}", projectId);
      return false;
    }
    return authorizationService.hasPermission(user, projectOpt.get(), permission);
  }

  private boolean evaluateTimeEntryPermissionById(User user, Long timeEntryId, String permission) {
    Optional<TimeEntry> entryOpt = timeEntryRepository.findById(timeEntryId);
    if (entryOpt.isEmpty()) {
      log.debug("TimeEntry not found with id: {}", timeEntryId);
      return false;
    }
    return evaluateTimeEntryPermission(user, entryOpt.get(), permission);
  }
}
