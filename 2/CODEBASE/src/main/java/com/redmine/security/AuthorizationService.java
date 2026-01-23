package com.redmine.security;

import com.redmine.model.entity.Member;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.Role;
import com.redmine.model.entity.TimeEntry;
import com.redmine.model.entity.User;
import com.redmine.repository.MemberRepository;
import com.redmine.repository.RoleRepository;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationService {

  private static final Logger log = LoggerFactory.getLogger(AuthorizationService.class);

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
      return roles.stream().anyMatch(role -> role.hasPermission(permission));
    }

    return hasNonMemberPermission(project, permission);
  }

  public boolean canViewTimeEntries(User user, Project project) {
    return hasPermission(user, project, "view_time_entries");
  }

  public boolean canLogTime(User user, Project project) {
    return hasPermission(user, project, "log_time");
  }

  public boolean canEditTimeEntry(User user, TimeEntry entry) {
    Project project = entry.getProject();

    if (hasPermission(user, project, "edit_time_entries")) {
      return true;
    }

    if (user.getId().equals(entry.getUserId())
        && hasPermission(user, project, "edit_own_time_entries")) {
      return true;
    }

    return false;
  }

  public boolean canDeleteTimeEntry(User user, TimeEntry entry) {
    return canEditTimeEntry(user, entry);
  }

  public boolean canLogTimeForOthers(User user, Project project) {
    return hasPermission(user, project, "log_time_for_other_users");
  }

  public boolean canViewTimeEntry(User user, TimeEntry entry) {
    Project project = entry.getProject();

    if (!canViewTimeEntries(user, project)) {
      return false;
    }

    if (user.getId().equals(entry.getUserId())) {
      return true;
    }

    Optional<Member> memberOpt =
        memberRepository.findByUserIdAndProjectId(user.getId(), project.getId());
    if (memberOpt.isPresent()) {
      Member member = memberOpt.get();
      for (Role role : member.getRoles()) {
        String visibility = role.getTimeEntriesVisibility();
        if ("all".equals(visibility)) {
          return true;
        }
      }
    }

    return user.isAdmin();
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
}
