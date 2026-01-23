package com.redmine.security;

import com.redmine.model.entity.Member;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.Role;
import com.redmine.model.entity.TimeEntry;
import com.redmine.model.entity.User;
import com.redmine.repository.MemberRepository;
import com.redmine.repository.RoleRepository;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationService {

  private static final Logger log = LoggerFactory.getLogger(AuthorizationService.class);

  public static final String VISIBILITY_ALL = "all";
  public static final String VISIBILITY_OWN = "own";

  public static final String PERMISSION_VIEW_TIME_ENTRIES = "view_time_entries";
  public static final String PERMISSION_LOG_TIME = "log_time";
  public static final String PERMISSION_EDIT_TIME_ENTRIES = "edit_time_entries";
  public static final String PERMISSION_EDIT_OWN_TIME_ENTRIES = "edit_own_time_entries";
  public static final String PERMISSION_LOG_TIME_FOR_OTHER_USERS = "log_time_for_other_users";
  public static final String PERMISSION_VIEW_PROJECT = "view_project";

  private static final int BUILTIN_NON_MEMBER = 1;
  private static final int BUILTIN_ANONYMOUS = 2;

  private final MemberRepository memberRepository;
  private final RoleRepository roleRepository;

  public AuthorizationService(MemberRepository memberRepository, RoleRepository roleRepository) {
    this.memberRepository = memberRepository;
    this.roleRepository = roleRepository;
  }

  public boolean hasPermission(User user, Project project, String permission) {
    if (user == null) {
      return hasAnonymousPermission(project, permission);
    }

    if (user.isAdmin()) {
      log.debug("Admin user {} bypassing permission check for {}", user.getId(), permission);
      return true;
    }

    if (project == null) {
      return hasGlobalPermission(user, permission);
    }

    Optional<Member> memberOpt =
        memberRepository.findByUserIdAndProjectId(user.getId(), project.getId());

    if (memberOpt.isPresent()) {
      Member member = memberOpt.get();
      List<Role> roles = member.getRoles();
      boolean hasPermission = roles.stream().anyMatch(role -> role.hasPermission(permission));
      log.debug(
          "User {} permission {} on project {}: {}",
          user.getId(),
          permission,
          project.getId(),
          hasPermission);
      return hasPermission;
    }

    return hasNonMemberPermission(project, permission);
  }

  public boolean canViewTimeEntries(User user, Project project) {
    return hasPermission(user, project, PERMISSION_VIEW_TIME_ENTRIES);
  }

  public boolean canLogTime(User user, Project project) {
    return hasPermission(user, project, PERMISSION_LOG_TIME);
  }

  public boolean canEditTimeEntry(User user, TimeEntry entry) {
    if (user == null) {
      return false;
    }

    if (user.isAdmin()) {
      return true;
    }

    Project project = entry.getProject();

    if (hasPermission(user, project, PERMISSION_EDIT_TIME_ENTRIES)) {
      return true;
    }

    if (user.getId().equals(entry.getUserId())
        && hasPermission(user, project, PERMISSION_EDIT_OWN_TIME_ENTRIES)) {
      return true;
    }

    return false;
  }

  public boolean canEditTimeEntryWithProjectId(User user, TimeEntry entry, Long projectId) {
    if (user == null) {
      return false;
    }

    if (user.isAdmin()) {
      return true;
    }

    if (hasPermissionByProjectId(user, projectId, PERMISSION_EDIT_TIME_ENTRIES)) {
      return true;
    }

    if (user.getId().equals(entry.getUserId())
        && hasPermissionByProjectId(user, projectId, PERMISSION_EDIT_OWN_TIME_ENTRIES)) {
      return true;
    }

    return false;
  }

  public boolean canDeleteTimeEntry(User user, TimeEntry entry) {
    return canEditTimeEntry(user, entry);
  }

  public boolean canLogTimeForOthers(User user, Project project) {
    return hasPermission(user, project, PERMISSION_LOG_TIME_FOR_OTHER_USERS);
  }

  public boolean canLogTimeForOthersByProjectId(User user, Long projectId) {
    return hasPermissionByProjectId(user, projectId, PERMISSION_LOG_TIME_FOR_OTHER_USERS);
  }

  public boolean canViewTimeEntry(User user, TimeEntry entry) {
    if (user == null) {
      return canViewTimeEntryAnonymous(entry);
    }

    if (user.isAdmin()) {
      return true;
    }

    Project project = entry.getProject();

    if (!canViewTimeEntries(user, project)) {
      return false;
    }

    if (user.getId().equals(entry.getUserId())) {
      return true;
    }

    String visibility = getTimeEntriesVisibility(user, project);
    return VISIBILITY_ALL.equals(visibility);
  }

  public boolean canViewTimeEntryWithProjectId(User user, TimeEntry entry, Long projectId) {
    if (user == null) {
      return canViewTimeEntryAnonymousByProjectId(entry, projectId);
    }

    if (user.isAdmin()) {
      return true;
    }

    if (!hasPermissionByProjectId(user, projectId, PERMISSION_VIEW_TIME_ENTRIES)) {
      return false;
    }

    if (user.getId().equals(entry.getUserId())) {
      return true;
    }

    String visibility = getTimeEntriesVisibilityByProjectId(user, projectId);
    return VISIBILITY_ALL.equals(visibility);
  }

  public String getTimeEntriesVisibility(User user, Project project) {
    if (user == null) {
      return getAnonymousTimeEntriesVisibility(project);
    }

    if (user.isAdmin()) {
      return VISIBILITY_ALL;
    }

    if (project == null) {
      return getGlobalTimeEntriesVisibility(user);
    }

    Optional<Member> memberOpt =
        memberRepository.findByUserIdAndProjectId(user.getId(), project.getId());

    if (memberOpt.isPresent()) {
      Member member = memberOpt.get();
      return getBestVisibility(member.getRoles());
    }

    return getNonMemberTimeEntriesVisibility(project);
  }

  public String getTimeEntriesVisibilityByProjectId(User user, Long projectId) {
    if (user == null || projectId == null) {
      return VISIBILITY_OWN;
    }

    if (user.isAdmin()) {
      return VISIBILITY_ALL;
    }

    Optional<Member> memberOpt = memberRepository.findByUserIdAndProjectId(user.getId(), projectId);

    if (memberOpt.isPresent()) {
      Member member = memberOpt.get();
      return getBestVisibility(member.getRoles());
    }

    return VISIBILITY_OWN;
  }

  public List<TimeEntry> filterVisibleTimeEntries(
      User user, Project project, List<TimeEntry> entries) {
    if (entries == null || entries.isEmpty()) {
      return Collections.emptyList();
    }

    if (user == null) {
      return filterTimeEntriesForAnonymous(project, entries);
    }

    if (user.isAdmin()) {
      return entries;
    }

    if (!canViewTimeEntries(user, project)) {
      return Collections.emptyList();
    }

    String visibility = getTimeEntriesVisibility(user, project);

    if (VISIBILITY_ALL.equals(visibility)) {
      return entries;
    }

    return entries.stream()
        .filter(entry -> user.getId().equals(entry.getUserId()))
        .collect(Collectors.toList());
  }

  public List<Long> getVisibleUserIdsForTimeEntries(User user, Project project) {
    if (user == null) {
      return Collections.emptyList();
    }

    if (user.isAdmin()) {
      return null;
    }

    if (!canViewTimeEntries(user, project)) {
      return Collections.emptyList();
    }

    String visibility = getTimeEntriesVisibility(user, project);

    if (VISIBILITY_ALL.equals(visibility)) {
      return null;
    }

    return Collections.singletonList(user.getId());
  }

  public List<Role> getUserRolesForProject(User user, Project project) {
    if (user == null || project == null) {
      return Collections.emptyList();
    }

    Optional<Member> memberOpt =
        memberRepository.findByUserIdAndProjectId(user.getId(), project.getId());

    return memberOpt.map(Member::getRoles).orElse(Collections.emptyList());
  }

  public boolean isMemberOfProject(User user, Project project) {
    if (user == null || project == null) {
      return false;
    }

    return memberRepository.findByUserIdAndProjectId(user.getId(), project.getId()).isPresent();
  }

  public boolean canViewProject(User user, Project project) {
    if (project == null) {
      return false;
    }

    if (project.isPublic()) {
      return true;
    }

    if (user == null) {
      return false;
    }

    if (user.isAdmin()) {
      return true;
    }

    return isMemberOfProject(user, project);
  }

  public List<Long> getUserMemberProjectIds(User user) {
    if (user == null) {
      return Collections.emptyList();
    }

    List<Member> memberships = memberRepository.findByUserId(user.getId());
    return memberships.stream().map(Member::getProjectId).collect(Collectors.toList());
  }

  public boolean hasPermissionByProjectId(User user, Long projectId, String permission) {
    if (user == null || projectId == null) {
      return false;
    }

    if (user.isAdmin()) {
      return true;
    }

    Optional<Member> memberOpt = memberRepository.findByUserIdAndProjectId(user.getId(), projectId);

    if (memberOpt.isPresent()) {
      Member member = memberOpt.get();
      List<Role> roles = member.getRoles();
      return roles.stream().anyMatch(role -> role.hasPermission(permission));
    }

    return false;
  }

  private boolean hasGlobalPermission(User user, String permission) {
    List<Member> memberships = memberRepository.findByUserId(user.getId());
    return memberships.stream()
        .flatMap(m -> m.getRoles().stream())
        .anyMatch(role -> role.hasPermission(permission));
  }

  private boolean hasNonMemberPermission(Project project, String permission) {
    if (!project.isPublic()) {
      return false;
    }

    Optional<Role> nonMemberRole = roleRepository.findByBuiltin(BUILTIN_NON_MEMBER);
    return nonMemberRole.map(role -> role.hasPermission(permission)).orElse(false);
  }

  private boolean hasAnonymousPermission(Project project, String permission) {
    if (project == null || !project.isPublic()) {
      return false;
    }

    Optional<Role> anonymousRole = roleRepository.findByBuiltin(BUILTIN_ANONYMOUS);
    return anonymousRole.map(role -> role.hasPermission(permission)).orElse(false);
  }

  private String getBestVisibility(List<Role> roles) {
    if (roles == null || roles.isEmpty()) {
      return VISIBILITY_OWN;
    }

    for (Role role : roles) {
      String visibility = role.getTimeEntriesVisibility();
      if (VISIBILITY_ALL.equals(visibility)) {
        return VISIBILITY_ALL;
      }
    }

    return VISIBILITY_OWN;
  }

  private String getGlobalTimeEntriesVisibility(User user) {
    List<Member> memberships = memberRepository.findByUserId(user.getId());
    List<Role> allRoles =
        memberships.stream().flatMap(m -> m.getRoles().stream()).collect(Collectors.toList());
    return getBestVisibility(allRoles);
  }

  private String getAnonymousTimeEntriesVisibility(Project project) {
    if (project == null || !project.isPublic()) {
      return VISIBILITY_OWN;
    }

    Optional<Role> anonymousRole = roleRepository.findByBuiltin(BUILTIN_ANONYMOUS);
    return anonymousRole.map(role -> role.getTimeEntriesVisibility()).orElse(VISIBILITY_OWN);
  }

  private String getNonMemberTimeEntriesVisibility(Project project) {
    if (!project.isPublic()) {
      return VISIBILITY_OWN;
    }

    Optional<Role> nonMemberRole = roleRepository.findByBuiltin(BUILTIN_NON_MEMBER);
    return nonMemberRole.map(role -> role.getTimeEntriesVisibility()).orElse(VISIBILITY_OWN);
  }

  private boolean canViewTimeEntryAnonymous(TimeEntry entry) {
    Project project = entry.getProject();
    if (project == null || !project.isPublic()) {
      return false;
    }

    if (!hasAnonymousPermission(project, PERMISSION_VIEW_TIME_ENTRIES)) {
      return false;
    }

    String visibility = getAnonymousTimeEntriesVisibility(project);
    return VISIBILITY_ALL.equals(visibility);
  }

  private boolean canViewTimeEntryAnonymousByProjectId(TimeEntry entry, Long projectId) {
    return false;
  }

  private List<TimeEntry> filterTimeEntriesForAnonymous(Project project, List<TimeEntry> entries) {
    if (project == null || !project.isPublic()) {
      return Collections.emptyList();
    }

    if (!hasAnonymousPermission(project, PERMISSION_VIEW_TIME_ENTRIES)) {
      return Collections.emptyList();
    }

    String visibility = getAnonymousTimeEntriesVisibility(project);
    if (VISIBILITY_ALL.equals(visibility)) {
      return entries;
    }

    return Collections.emptyList();
  }
}
