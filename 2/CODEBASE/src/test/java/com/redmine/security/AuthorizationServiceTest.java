package com.redmine.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.redmine.model.entity.Member;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.Role;
import com.redmine.model.entity.TimeEntry;
import com.redmine.model.entity.User;
import com.redmine.repository.MemberRepository;
import com.redmine.repository.RoleRepository;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthorizationServiceTest {

  @Mock private MemberRepository memberRepository;

  @Mock private RoleRepository roleRepository;

  private AuthorizationService authorizationService;

  private User regularUser;
  private User adminUser;
  private User otherUser;
  private Project publicProject;
  private Project privateProject;
  private Role developerRole;
  private Role viewerRole;
  private Role nonMemberRole;
  private Role anonymousRole;
  private Member developerMember;
  private Member viewerMember;
  private TimeEntry ownTimeEntry;
  private TimeEntry otherTimeEntry;

  @BeforeEach
  void setUp() {
    authorizationService = new AuthorizationService(memberRepository, roleRepository);

    regularUser = new User();
    regularUser.setId(1L);
    regularUser.setLogin("developer");
    regularUser.setAdmin(false);

    adminUser = new User();
    adminUser.setId(2L);
    adminUser.setLogin("admin");
    adminUser.setAdmin(true);

    otherUser = new User();
    otherUser.setId(3L);
    otherUser.setLogin("other");
    otherUser.setAdmin(false);

    publicProject = new Project();
    publicProject.setId(1L);
    publicProject.setName("Public Project");
    publicProject.setIdentifier("public-project");
    publicProject.setPublic(true);

    privateProject = new Project();
    privateProject.setId(2L);
    privateProject.setName("Private Project");
    privateProject.setIdentifier("private-project");
    privateProject.setPublic(false);

    developerRole = new Role();
    developerRole.setId(1L);
    developerRole.setName("Developer");
    developerRole.setPermissions(
        "[:view_time_entries, :log_time, :edit_own_time_entries, :log_time_for_other_users]");
    developerRole.setTimeEntriesVisibility("all");

    viewerRole = new Role();
    viewerRole.setId(2L);
    viewerRole.setName("Viewer");
    viewerRole.setPermissions("[:view_time_entries]");
    viewerRole.setTimeEntriesVisibility("own");

    nonMemberRole = new Role();
    nonMemberRole.setId(3L);
    nonMemberRole.setName("Non member");
    nonMemberRole.setBuiltin(Role.BUILTIN_NON_MEMBER);
    nonMemberRole.setPermissions("[:view_time_entries]");
    nonMemberRole.setTimeEntriesVisibility("own");

    anonymousRole = new Role();
    anonymousRole.setId(4L);
    anonymousRole.setName("Anonymous");
    anonymousRole.setBuiltin(Role.BUILTIN_ANONYMOUS);
    anonymousRole.setPermissions("[:view_time_entries]");
    anonymousRole.setTimeEntriesVisibility("own");

    developerMember = new Member();
    developerMember.setId(1L);
    developerMember.setUserId(regularUser.getId());
    developerMember.setProjectId(publicProject.getId());
    developerMember.setRoles(Collections.singletonList(developerRole));

    viewerMember = new Member();
    viewerMember.setId(2L);
    viewerMember.setUserId(otherUser.getId());
    viewerMember.setProjectId(publicProject.getId());
    viewerMember.setRoles(Collections.singletonList(viewerRole));

    ownTimeEntry = new TimeEntry();
    ownTimeEntry.setId(1L);
    ownTimeEntry.setUserId(regularUser.getId());
    ownTimeEntry.setProjectId(publicProject.getId());
    ownTimeEntry.setProject(publicProject);

    otherTimeEntry = new TimeEntry();
    otherTimeEntry.setId(2L);
    otherTimeEntry.setUserId(otherUser.getId());
    otherTimeEntry.setProjectId(publicProject.getId());
    otherTimeEntry.setProject(publicProject);
  }

  @Nested
  @DisplayName("Admin Bypass Tests")
  class AdminBypassTests {

    @Test
    @DisplayName("Admin should bypass all permission checks")
    void adminBypassesAllPermissionChecks() {
      assertTrue(authorizationService.hasPermission(adminUser, publicProject, "view_time_entries"));
      assertTrue(authorizationService.hasPermission(adminUser, publicProject, "log_time"));
      assertTrue(authorizationService.hasPermission(adminUser, publicProject, "edit_time_entries"));
      assertTrue(
          authorizationService.hasPermission(adminUser, publicProject, "edit_own_time_entries"));
      assertTrue(
          authorizationService.hasPermission(adminUser, publicProject, "log_time_for_other_users"));
      assertTrue(
          authorizationService.hasPermission(adminUser, privateProject, "view_time_entries"));
    }

    @Test
    @DisplayName("Admin can view any time entry")
    void adminCanViewAnyTimeEntry() {
      assertTrue(authorizationService.canViewTimeEntry(adminUser, ownTimeEntry));
      assertTrue(authorizationService.canViewTimeEntry(adminUser, otherTimeEntry));
    }

    @Test
    @DisplayName("Admin can edit any time entry")
    void adminCanEditAnyTimeEntry() {
      assertTrue(authorizationService.canEditTimeEntry(adminUser, ownTimeEntry));
      assertTrue(authorizationService.canEditTimeEntry(adminUser, otherTimeEntry));
    }

    @Test
    @DisplayName("Admin can delete any time entry")
    void adminCanDeleteAnyTimeEntry() {
      assertTrue(authorizationService.canDeleteTimeEntry(adminUser, ownTimeEntry));
      assertTrue(authorizationService.canDeleteTimeEntry(adminUser, otherTimeEntry));
    }

    @Test
    @DisplayName("Admin has 'all' visibility for time entries")
    void adminHasAllVisibility() {
      assertEquals(
          AuthorizationService.VISIBILITY_ALL,
          authorizationService.getTimeEntriesVisibility(adminUser, publicProject));
      assertEquals(
          AuthorizationService.VISIBILITY_ALL,
          authorizationService.getTimeEntriesVisibility(adminUser, privateProject));
    }
  }

  @Nested
  @DisplayName("Regular User Permission Tests")
  class RegularUserPermissionTests {

    @Test
    @DisplayName("User with view_time_entries permission can view time entries")
    void userWithPermissionCanViewTimeEntries() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(authorizationService.canViewTimeEntries(regularUser, publicProject));
    }

    @Test
    @DisplayName("User without view_time_entries permission cannot view time entries")
    void userWithoutPermissionCannotViewTimeEntries() {
      Role noPermRole = new Role();
      noPermRole.setPermissions("[]");
      Member noPermMember = new Member();
      noPermMember.setRoles(Collections.singletonList(noPermRole));

      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(noPermMember));

      assertFalse(authorizationService.canViewTimeEntries(regularUser, publicProject));
    }

    @Test
    @DisplayName("User with log_time permission can log time")
    void userWithPermissionCanLogTime() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(authorizationService.canLogTime(regularUser, publicProject));
    }

    @Test
    @DisplayName("User with edit_own_time_entries can edit own entries")
    void userCanEditOwnTimeEntries() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(authorizationService.canEditTimeEntry(regularUser, ownTimeEntry));
    }

    @Test
    @DisplayName("User with edit_own_time_entries cannot edit others' entries")
    void userCannotEditOthersTimeEntries() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertFalse(authorizationService.canEditTimeEntry(regularUser, otherTimeEntry));
    }

    @Test
    @DisplayName("User with edit_time_entries can edit any entry")
    void userWithEditAllCanEditAnyEntry() {
      Role editAllRole = new Role();
      editAllRole.setPermissions("[:view_time_entries, :edit_time_entries]");
      Member editAllMember = new Member();
      editAllMember.setRoles(Collections.singletonList(editAllRole));

      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(editAllMember));

      assertTrue(authorizationService.canEditTimeEntry(regularUser, otherTimeEntry));
    }

    @Test
    @DisplayName("User with log_time_for_other_users can log time for others")
    void userCanLogTimeForOthers() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(authorizationService.canLogTimeForOthers(regularUser, publicProject));
    }
  }

  @Nested
  @DisplayName("Visibility Filtering Tests")
  class VisibilityFilteringTests {

    @Test
    @DisplayName("User with 'all' visibility can see all time entries")
    void userWithAllVisibilityCanSeeAllEntries() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(authorizationService.canViewTimeEntry(regularUser, ownTimeEntry));
      assertTrue(authorizationService.canViewTimeEntry(regularUser, otherTimeEntry));
    }

    @Test
    @DisplayName("User with 'own' visibility can only see own time entries")
    void userWithOwnVisibilityCanOnlySeeOwnEntries() {
      when(memberRepository.findByUserIdAndProjectId(otherUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(viewerMember));

      TimeEntry viewerOwnEntry = new TimeEntry();
      viewerOwnEntry.setId(3L);
      viewerOwnEntry.setUserId(otherUser.getId());
      viewerOwnEntry.setProject(publicProject);

      TimeEntry someoneElseEntry = new TimeEntry();
      someoneElseEntry.setId(4L);
      someoneElseEntry.setUserId(regularUser.getId());
      someoneElseEntry.setProject(publicProject);

      assertTrue(authorizationService.canViewTimeEntry(otherUser, viewerOwnEntry));
      assertFalse(authorizationService.canViewTimeEntry(otherUser, someoneElseEntry));
    }

    @Test
    @DisplayName("getTimeEntriesVisibility returns 'all' for role with all visibility")
    void getVisibilityReturnsAllForAllRole() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertEquals(
          AuthorizationService.VISIBILITY_ALL,
          authorizationService.getTimeEntriesVisibility(regularUser, publicProject));
    }

    @Test
    @DisplayName("getTimeEntriesVisibility returns 'own' for role with own visibility")
    void getVisibilityReturnsOwnForOwnRole() {
      when(memberRepository.findByUserIdAndProjectId(otherUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(viewerMember));

      assertEquals(
          AuthorizationService.VISIBILITY_OWN,
          authorizationService.getTimeEntriesVisibility(otherUser, publicProject));
    }

    @Test
    @DisplayName("filterVisibleTimeEntries returns all entries for user with 'all' visibility")
    void filterReturnsAllForAllVisibility() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      List<TimeEntry> entries = Arrays.asList(ownTimeEntry, otherTimeEntry);
      List<TimeEntry> filtered =
          authorizationService.filterVisibleTimeEntries(regularUser, publicProject, entries);

      assertEquals(2, filtered.size());
    }

    @Test
    @DisplayName("filterVisibleTimeEntries returns only own entries for user with 'own' visibility")
    void filterReturnsOwnForOwnVisibility() {
      when(memberRepository.findByUserIdAndProjectId(otherUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(viewerMember));

      TimeEntry viewerEntry = new TimeEntry();
      viewerEntry.setId(3L);
      viewerEntry.setUserId(otherUser.getId());
      viewerEntry.setProject(publicProject);

      List<TimeEntry> entries = Arrays.asList(ownTimeEntry, otherTimeEntry, viewerEntry);
      List<TimeEntry> filtered =
          authorizationService.filterVisibleTimeEntries(otherUser, publicProject, entries);

      assertEquals(2, filtered.size());
      assertTrue(filtered.stream().allMatch(e -> e.getUserId().equals(otherUser.getId())));
    }

    @Test
    @DisplayName("Best visibility is selected when user has multiple roles")
    void bestVisibilitySelectedForMultipleRoles() {
      Member multiRoleMember = new Member();
      multiRoleMember.setRoles(Arrays.asList(viewerRole, developerRole));

      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(multiRoleMember));

      assertEquals(
          AuthorizationService.VISIBILITY_ALL,
          authorizationService.getTimeEntriesVisibility(regularUser, publicProject));
    }
  }

  @Nested
  @DisplayName("Anonymous User Tests")
  class AnonymousUserTests {

    @Test
    @DisplayName("Anonymous user can view time entries on public project with permission")
    void anonymousCanViewOnPublicProjectWithPermission() {
      when(roleRepository.findByBuiltin(Role.BUILTIN_ANONYMOUS))
          .thenReturn(Optional.of(anonymousRole));

      assertTrue(authorizationService.canViewTimeEntries(null, publicProject));
    }

    @Test
    @DisplayName("Anonymous user cannot view time entries on private project")
    void anonymousCannotViewOnPrivateProject() {
      assertFalse(authorizationService.canViewTimeEntries(null, privateProject));
    }

    @Test
    @DisplayName("Anonymous user cannot log time")
    void anonymousCannotLogTime() {
      when(roleRepository.findByBuiltin(Role.BUILTIN_ANONYMOUS))
          .thenReturn(Optional.of(anonymousRole));

      assertFalse(authorizationService.canLogTime(null, publicProject));
    }

    @Test
    @DisplayName("Anonymous user cannot edit time entries")
    void anonymousCannotEditTimeEntries() {
      assertFalse(authorizationService.canEditTimeEntry(null, ownTimeEntry));
    }

    @Test
    @DisplayName("Anonymous user with 'all' visibility can view any time entry")
    void anonymousWithAllVisibilityCanViewAnyEntry() {
      Role anonymousAllRole = new Role();
      anonymousAllRole.setBuiltin(Role.BUILTIN_ANONYMOUS);
      anonymousAllRole.setPermissions("[:view_time_entries]");
      anonymousAllRole.setTimeEntriesVisibility("all");

      when(roleRepository.findByBuiltin(Role.BUILTIN_ANONYMOUS))
          .thenReturn(Optional.of(anonymousAllRole));

      assertTrue(authorizationService.canViewTimeEntry(null, ownTimeEntry));
    }

    @Test
    @DisplayName("Anonymous user with 'own' visibility cannot view any time entry")
    void anonymousWithOwnVisibilityCannotViewEntries() {
      when(roleRepository.findByBuiltin(Role.BUILTIN_ANONYMOUS))
          .thenReturn(Optional.of(anonymousRole));

      assertFalse(authorizationService.canViewTimeEntry(null, ownTimeEntry));
    }
  }

  @Nested
  @DisplayName("Non-Member User Tests")
  class NonMemberUserTests {

    @Test
    @DisplayName("Non-member can view time entries on public project with permission")
    void nonMemberCanViewOnPublicProjectWithPermission() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.empty());
      when(roleRepository.findByBuiltin(Role.BUILTIN_NON_MEMBER))
          .thenReturn(Optional.of(nonMemberRole));

      assertTrue(authorizationService.canViewTimeEntries(regularUser, publicProject));
    }

    @Test
    @DisplayName("Non-member cannot view time entries on private project")
    void nonMemberCannotViewOnPrivateProject() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), privateProject.getId()))
          .thenReturn(Optional.empty());

      assertFalse(authorizationService.canViewTimeEntries(regularUser, privateProject));
    }

    @Test
    @DisplayName("Non-member cannot log time even on public project")
    void nonMemberCannotLogTime() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.empty());
      when(roleRepository.findByBuiltin(Role.BUILTIN_NON_MEMBER))
          .thenReturn(Optional.of(nonMemberRole));

      assertFalse(authorizationService.canLogTime(regularUser, publicProject));
    }

    @Test
    @DisplayName("Non-member visibility defaults to 'own'")
    void nonMemberVisibilityDefaultsToOwn() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.empty());
      when(roleRepository.findByBuiltin(Role.BUILTIN_NON_MEMBER))
          .thenReturn(Optional.of(nonMemberRole));

      assertEquals(
          AuthorizationService.VISIBILITY_OWN,
          authorizationService.getTimeEntriesVisibility(regularUser, publicProject));
    }
  }

  @Nested
  @DisplayName("Project Membership Tests")
  class ProjectMembershipTests {

    @Test
    @DisplayName("isMemberOfProject returns true for member")
    void isMemberReturnsTrueForMember() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(authorizationService.isMemberOfProject(regularUser, publicProject));
    }

    @Test
    @DisplayName("isMemberOfProject returns false for non-member")
    void isMemberReturnsFalseForNonMember() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.empty());

      assertFalse(authorizationService.isMemberOfProject(regularUser, publicProject));
    }

    @Test
    @DisplayName("isMemberOfProject returns false for null user")
    void isMemberReturnsFalseForNullUser() {
      assertFalse(authorizationService.isMemberOfProject(null, publicProject));
    }

    @Test
    @DisplayName("getUserRolesForProject returns roles for member")
    void getUserRolesReturnsRolesForMember() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      List<Role> roles = authorizationService.getUserRolesForProject(regularUser, publicProject);

      assertEquals(1, roles.size());
      assertEquals(developerRole.getId(), roles.get(0).getId());
    }

    @Test
    @DisplayName("getUserRolesForProject returns empty list for non-member")
    void getUserRolesReturnsEmptyForNonMember() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.empty());

      List<Role> roles = authorizationService.getUserRolesForProject(regularUser, publicProject);

      assertTrue(roles.isEmpty());
    }
  }

  @Nested
  @DisplayName("Permission by Project ID Tests")
  class PermissionByProjectIdTests {

    @Test
    @DisplayName("hasPermissionByProjectId works for member")
    void hasPermissionByProjectIdWorksForMember() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(
          authorizationService.hasPermissionByProjectId(
              regularUser, publicProject.getId(), "view_time_entries"));
    }

    @Test
    @DisplayName("hasPermissionByProjectId returns false for non-member")
    void hasPermissionByProjectIdReturnsFalseForNonMember() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.empty());

      assertFalse(
          authorizationService.hasPermissionByProjectId(
              regularUser, publicProject.getId(), "view_time_entries"));
    }

    @Test
    @DisplayName("Admin bypasses hasPermissionByProjectId")
    void adminBypassesHasPermissionByProjectId() {
      assertTrue(
          authorizationService.hasPermissionByProjectId(
              adminUser, publicProject.getId(), "view_time_entries"));
    }

    @Test
    @DisplayName("canLogTimeForOthersByProjectId works correctly")
    void canLogTimeForOthersByProjectIdWorks() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertTrue(
          authorizationService.canLogTimeForOthersByProjectId(regularUser, publicProject.getId()));
    }
  }

  @Nested
  @DisplayName("Edge Cases")
  class EdgeCaseTests {

    @Test
    @DisplayName("Null user returns false for edit operations")
    void nullUserReturnsFalseForEdit() {
      assertFalse(authorizationService.canEditTimeEntry(null, ownTimeEntry));
      assertFalse(authorizationService.canDeleteTimeEntry(null, ownTimeEntry));
    }

    @Test
    @DisplayName("Empty entries list returns empty filtered list")
    void emptyEntriesReturnsEmptyFiltered() {
      List<TimeEntry> filtered =
          authorizationService.filterVisibleTimeEntries(
              regularUser, publicProject, Collections.emptyList());

      assertTrue(filtered.isEmpty());
    }

    @Test
    @DisplayName("Null entries list returns empty filtered list")
    void nullEntriesReturnsEmptyFiltered() {
      List<TimeEntry> filtered =
          authorizationService.filterVisibleTimeEntries(regularUser, publicProject, null);

      assertTrue(filtered.isEmpty());
    }

    @Test
    @DisplayName("getVisibleUserIdsForTimeEntries returns null for admin (all users)")
    void getVisibleUserIdsReturnsNullForAdmin() {
      assertNull(authorizationService.getVisibleUserIdsForTimeEntries(adminUser, publicProject));
    }

    @Test
    @DisplayName("getVisibleUserIdsForTimeEntries returns user ID for 'own' visibility")
    void getVisibleUserIdsReturnsUserIdForOwnVisibility() {
      when(memberRepository.findByUserIdAndProjectId(otherUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(viewerMember));

      List<Long> userIds =
          authorizationService.getVisibleUserIdsForTimeEntries(otherUser, publicProject);

      assertEquals(1, userIds.size());
      assertEquals(otherUser.getId(), userIds.get(0));
    }

    @Test
    @DisplayName("getVisibleUserIdsForTimeEntries returns null for 'all' visibility")
    void getVisibleUserIdsReturnsNullForAllVisibility() {
      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(developerMember));

      assertNull(authorizationService.getVisibleUserIdsForTimeEntries(regularUser, publicProject));
    }

    @Test
    @DisplayName("getVisibleUserIdsForTimeEntries returns empty for no view permission")
    void getVisibleUserIdsReturnsEmptyForNoPermission() {
      Role noPermRole = new Role();
      noPermRole.setPermissions("[]");
      Member noPermMember = new Member();
      noPermMember.setRoles(Collections.singletonList(noPermRole));

      when(memberRepository.findByUserIdAndProjectId(regularUser.getId(), publicProject.getId()))
          .thenReturn(Optional.of(noPermMember));

      List<Long> userIds =
          authorizationService.getVisibleUserIdsForTimeEntries(regularUser, publicProject);

      assertTrue(userIds.isEmpty());
    }
  }

  @Nested
  @DisplayName("Global Permission Tests")
  class GlobalPermissionTests {

    @Test
    @DisplayName("User with permission in any project has global permission")
    void userWithAnyProjectPermissionHasGlobalPermission() {
      when(memberRepository.findByUserId(regularUser.getId()))
          .thenReturn(Collections.singletonList(developerMember));

      assertTrue(authorizationService.hasPermission(regularUser, null, "view_time_entries"));
    }

    @Test
    @DisplayName("User without permission in any project lacks global permission")
    void userWithoutAnyProjectPermissionLacksGlobalPermission() {
      Role noPermRole = new Role();
      noPermRole.setPermissions("[]");
      Member noPermMember = new Member();
      noPermMember.setRoles(Collections.singletonList(noPermRole));

      when(memberRepository.findByUserId(regularUser.getId()))
          .thenReturn(Collections.singletonList(noPermMember));

      assertFalse(authorizationService.hasPermission(regularUser, null, "view_time_entries"));
    }
  }
}
