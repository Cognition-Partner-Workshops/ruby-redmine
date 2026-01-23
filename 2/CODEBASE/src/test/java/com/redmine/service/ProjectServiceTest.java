package com.redmine.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.model.dto.MembershipDto;
import com.redmine.model.dto.ProjectDto;
import com.redmine.model.dto.VersionDto;
import com.redmine.model.entity.Member;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.Role;
import com.redmine.model.entity.User;
import com.redmine.model.entity.Version;
import com.redmine.repository.MemberRepository;
import com.redmine.repository.ProjectRepository;
import com.redmine.repository.VersionRepository;
import com.redmine.security.AuthorizationService;
import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

  @Mock private ProjectRepository projectRepository;
  @Mock private MemberRepository memberRepository;
  @Mock private VersionRepository versionRepository;
  @Mock private AuthorizationService authorizationService;

  private ProjectService projectService;

  private User regularUser;
  private User adminUser;
  private Project publicProject;
  private Project privateProject;
  private Project parentProject;
  private Member member;
  private Role developerRole;
  private Version version;

  @BeforeEach
  void setUp() throws Exception {
    projectService =
        new ProjectService(
            projectRepository, memberRepository, versionRepository, authorizationService);

    Field defaultLimitField = ProjectService.class.getDeclaredField("defaultLimit");
    defaultLimitField.setAccessible(true);
    defaultLimitField.setInt(projectService, 25);

    Field maxLimitField = ProjectService.class.getDeclaredField("maxLimit");
    maxLimitField.setAccessible(true);
    maxLimitField.setInt(projectService, 100);

    regularUser = new User();
    regularUser.setId(1L);
    regularUser.setLogin("developer");
    regularUser.setFirstname("John");
    regularUser.setLastname("Doe");
    regularUser.setAdmin(false);

    adminUser = new User();
    adminUser.setId(2L);
    adminUser.setLogin("admin");
    adminUser.setAdmin(true);

    parentProject = new Project();
    parentProject.setId(10L);
    parentProject.setName("Parent Project");
    parentProject.setIdentifier("parent-project");
    parentProject.setPublic(true);
    parentProject.setStatus(Project.STATUS_ACTIVE);

    publicProject = new Project();
    publicProject.setId(1L);
    publicProject.setName("Public Project");
    publicProject.setIdentifier("public-project");
    publicProject.setDescription("A public project");
    publicProject.setHomepage("https://example.com");
    publicProject.setPublic(true);
    publicProject.setStatus(Project.STATUS_ACTIVE);
    publicProject.setParentId(parentProject.getId());
    publicProject.setCreatedOn(Instant.now());
    publicProject.setUpdatedOn(Instant.now());

    privateProject = new Project();
    privateProject.setId(2L);
    privateProject.setName("Private Project");
    privateProject.setIdentifier("private-project");
    privateProject.setPublic(false);
    privateProject.setStatus(Project.STATUS_ACTIVE);

    developerRole = new Role();
    developerRole.setId(1L);
    developerRole.setName("Developer");

    member = new Member();
    member.setId(1L);
    member.setUserId(regularUser.getId());
    member.setUser(regularUser);
    member.setProjectId(publicProject.getId());
    member.setProject(publicProject);
    member.setRoles(Collections.singletonList(developerRole));

    version = new Version();
    version.setId(1L);
    version.setName("1.0.0");
    version.setDescription("First release");
    version.setProjectId(publicProject.getId());
    version.setProject(publicProject);
    version.setStatus(Version.STATUS_OPEN);
    version.setSharing(Version.SHARING_NONE);
    version.setEffectiveDate(LocalDate.of(2026, 3, 1));
    version.setCreatedOn(Instant.now());
    version.setUpdatedOn(Instant.now());
  }

  @Nested
  @DisplayName("Find Visible Projects Tests")
  class FindVisibleProjectsTests {

    @Test
    @DisplayName("Admin can see all projects")
    void adminCanSeeAllProjects() {
      Page<Project> projectPage = new PageImpl<>(Arrays.asList(publicProject, privateProject));
      when(projectRepository.findAllSorted(any(Pageable.class))).thenReturn(projectPage);

      Page<Project> result = projectService.findVisibleProjects(adminUser, null, 0, 25);

      assertEquals(2, result.getTotalElements());
      verify(projectRepository).findAllSorted(any(Pageable.class));
    }

    @Test
    @DisplayName("Admin can filter by status")
    void adminCanFilterByStatus() {
      Page<Project> projectPage = new PageImpl<>(Collections.singletonList(publicProject));
      when(projectRepository.findByStatus(eq(Project.STATUS_ACTIVE), any(Pageable.class)))
          .thenReturn(projectPage);

      Page<Project> result =
          projectService.findVisibleProjects(adminUser, Project.STATUS_ACTIVE, 0, 25);

      assertEquals(1, result.getTotalElements());
      verify(projectRepository).findByStatus(eq(Project.STATUS_ACTIVE), any(Pageable.class));
    }

    @Test
    @DisplayName("Anonymous user can only see public projects")
    void anonymousCanOnlySeePublicProjects() {
      Page<Project> projectPage = new PageImpl<>(Collections.singletonList(publicProject));
      when(projectRepository.findAllPublicSorted(any(Pageable.class))).thenReturn(projectPage);

      Page<Project> result = projectService.findVisibleProjects(null, null, 0, 25);

      assertEquals(1, result.getTotalElements());
      verify(projectRepository).findAllPublicSorted(any(Pageable.class));
    }

    @Test
    @DisplayName("Regular user can see public projects and member projects")
    void regularUserCanSeePublicAndMemberProjects() {
      List<Long> memberProjectIds = Collections.singletonList(privateProject.getId());
      when(authorizationService.getUserMemberProjectIds(regularUser)).thenReturn(memberProjectIds);

      Page<Project> projectPage = new PageImpl<>(Arrays.asList(publicProject, privateProject));
      when(projectRepository.findAllVisibleSorted(eq(memberProjectIds), any(Pageable.class)))
          .thenReturn(projectPage);

      Page<Project> result = projectService.findVisibleProjects(regularUser, null, 0, 25);

      assertEquals(2, result.getTotalElements());
      verify(projectRepository).findAllVisibleSorted(eq(memberProjectIds), any(Pageable.class));
    }

    @Test
    @DisplayName("User with no memberships sees only public projects")
    void userWithNoMembershipsSeesOnlyPublicProjects() {
      when(authorizationService.getUserMemberProjectIds(regularUser))
          .thenReturn(Collections.emptyList());

      Page<Project> projectPage = new PageImpl<>(Collections.singletonList(publicProject));
      when(projectRepository.findAllPublicSorted(any(Pageable.class))).thenReturn(projectPage);

      Page<Project> result = projectService.findVisibleProjects(regularUser, null, 0, 25);

      assertEquals(1, result.getTotalElements());
      verify(projectRepository).findAllPublicSorted(any(Pageable.class));
    }
  }

  @Nested
  @DisplayName("Find By ID Tests")
  class FindByIdTests {

    @Test
    @DisplayName("Find project by ID successfully")
    void findByIdSuccessfully() {
      when(projectRepository.findById(publicProject.getId()))
          .thenReturn(Optional.of(publicProject));
      when(authorizationService.canViewProject(regularUser, publicProject)).thenReturn(true);

      Project result = projectService.findById(publicProject.getId(), regularUser);

      assertEquals(publicProject.getId(), result.getId());
      assertEquals(publicProject.getName(), result.getName());
    }

    @Test
    @DisplayName("Find project by ID throws not found")
    void findByIdThrowsNotFound() {
      when(projectRepository.findById(999L)).thenReturn(Optional.empty());

      assertThrows(
          ResourceNotFoundException.class, () -> projectService.findById(999L, regularUser));
    }

    @Test
    @DisplayName("Find project by ID throws forbidden for private project")
    void findByIdThrowsForbiddenForPrivateProject() {
      when(projectRepository.findById(privateProject.getId()))
          .thenReturn(Optional.of(privateProject));
      when(authorizationService.canViewProject(regularUser, privateProject)).thenReturn(false);

      assertThrows(
          ForbiddenException.class,
          () -> projectService.findById(privateProject.getId(), regularUser));
    }
  }

  @Nested
  @DisplayName("Find By Identifier Tests")
  class FindByIdentifierTests {

    @Test
    @DisplayName("Find project by identifier successfully")
    void findByIdentifierSuccessfully() {
      when(projectRepository.findByIdentifier(publicProject.getIdentifier()))
          .thenReturn(Optional.of(publicProject));
      when(authorizationService.canViewProject(regularUser, publicProject)).thenReturn(true);

      Project result = projectService.findByIdentifier(publicProject.getIdentifier(), regularUser);

      assertEquals(publicProject.getId(), result.getId());
      assertEquals(publicProject.getIdentifier(), result.getIdentifier());
    }

    @Test
    @DisplayName("Find project by identifier throws not found")
    void findByIdentifierThrowsNotFound() {
      when(projectRepository.findByIdentifier("nonexistent")).thenReturn(Optional.empty());

      assertThrows(
          ResourceNotFoundException.class,
          () -> projectService.findByIdentifier("nonexistent", regularUser));
    }
  }

  @Nested
  @DisplayName("Find By ID or Identifier Tests")
  class FindByIdOrIdentifierTests {

    @Test
    @DisplayName("Find by numeric ID")
    void findByNumericId() {
      when(projectRepository.findById(1L)).thenReturn(Optional.of(publicProject));
      when(authorizationService.canViewProject(regularUser, publicProject)).thenReturn(true);

      Project result = projectService.findByIdOrIdentifier("1", regularUser);

      assertEquals(publicProject.getId(), result.getId());
      verify(projectRepository).findById(1L);
    }

    @Test
    @DisplayName("Find by string identifier")
    void findByStringIdentifier() {
      when(projectRepository.findByIdentifier("public-project"))
          .thenReturn(Optional.of(publicProject));
      when(authorizationService.canViewProject(regularUser, publicProject)).thenReturn(true);

      Project result = projectService.findByIdOrIdentifier("public-project", regularUser);

      assertEquals(publicProject.getId(), result.getId());
      verify(projectRepository).findByIdentifier("public-project");
    }
  }

  @Nested
  @DisplayName("Find Project Memberships Tests")
  class FindProjectMembershipsTests {

    @Test
    @DisplayName("Find memberships successfully")
    void findMembershipsSuccessfully() {
      when(authorizationService.canViewProject(regularUser, publicProject)).thenReturn(true);
      when(memberRepository.findByProjectIdWithRoles(publicProject.getId()))
          .thenReturn(Collections.singletonList(member));

      List<Member> result =
          projectService.findProjectMemberships(publicProject, regularUser, 0, 25);

      assertEquals(1, result.size());
      assertEquals(member.getId(), result.get(0).getId());
    }

    @Test
    @DisplayName("Find memberships throws forbidden")
    void findMembershipsThrowsForbidden() {
      when(authorizationService.canViewProject(regularUser, privateProject)).thenReturn(false);

      assertThrows(
          ForbiddenException.class,
          () -> projectService.findProjectMemberships(privateProject, regularUser, 0, 25));
    }

    @Test
    @DisplayName("Find memberships with pagination")
    void findMembershipsWithPagination() {
      Member member2 = new Member();
      member2.setId(2L);
      Member member3 = new Member();
      member3.setId(3L);

      when(authorizationService.canViewProject(regularUser, publicProject)).thenReturn(true);
      when(memberRepository.findByProjectIdWithRoles(publicProject.getId()))
          .thenReturn(Arrays.asList(member, member2, member3));

      List<Member> result = projectService.findProjectMemberships(publicProject, regularUser, 1, 1);

      assertEquals(1, result.size());
      assertEquals(member2.getId(), result.get(0).getId());
    }
  }

  @Nested
  @DisplayName("Find Project Versions Tests")
  class FindProjectVersionsTests {

    @Test
    @DisplayName("Find versions successfully")
    void findVersionsSuccessfully() {
      when(authorizationService.canViewProject(regularUser, publicProject)).thenReturn(true);
      when(versionRepository.findByProjectIdSorted(publicProject.getId()))
          .thenReturn(Collections.singletonList(version));

      List<Version> result = projectService.findProjectVersions(publicProject, regularUser);

      assertEquals(1, result.size());
      assertEquals(version.getId(), result.get(0).getId());
    }

    @Test
    @DisplayName("Find versions throws forbidden")
    void findVersionsThrowsForbidden() {
      when(authorizationService.canViewProject(regularUser, privateProject)).thenReturn(false);

      assertThrows(
          ForbiddenException.class,
          () -> projectService.findProjectVersions(privateProject, regularUser));
    }
  }

  @Nested
  @DisplayName("DTO Conversion Tests")
  class DtoConversionTests {

    @Test
    @DisplayName("Convert project to DTO")
    void convertProjectToDto() {
      when(projectRepository.findById(parentProject.getId()))
          .thenReturn(Optional.of(parentProject));

      ProjectDto dto = projectService.toDto(publicProject);

      assertEquals(publicProject.getId(), dto.getId());
      assertEquals(publicProject.getName(), dto.getName());
      assertEquals(publicProject.getIdentifier(), dto.getIdentifier());
      assertEquals(publicProject.getDescription(), dto.getDescription());
      assertEquals(publicProject.getHomepage(), dto.getHomepage());
      assertEquals(publicProject.getStatus(), dto.getStatus());
      assertEquals(publicProject.isPublic(), dto.getIsPublic());
      assertNotNull(dto.getParent());
      assertEquals(parentProject.getId(), dto.getParent().getId());
      assertEquals(parentProject.getName(), dto.getParent().getName());
    }

    @Test
    @DisplayName("Convert project without parent to DTO")
    void convertProjectWithoutParentToDto() {
      privateProject.setParentId(null);

      ProjectDto dto = projectService.toDto(privateProject);

      assertEquals(privateProject.getId(), dto.getId());
      assertNull(dto.getParent());
    }

    @Test
    @DisplayName("Convert membership to DTO")
    void convertMembershipToDto() {
      MembershipDto dto = projectService.toMembershipDto(member);

      assertEquals(member.getId(), dto.getId());
      assertNotNull(dto.getProject());
      assertEquals(publicProject.getId(), dto.getProject().getId());
      assertNotNull(dto.getUser());
      assertEquals(regularUser.getId(), dto.getUser().getId());
      assertEquals(1, dto.getRoles().size());
      assertEquals(developerRole.getId(), dto.getRoles().get(0).getId());
    }

    @Test
    @DisplayName("Convert group membership to DTO")
    void convertGroupMembershipToDto() {
      User group = new User();
      group.setId(100L);
      group.setType("Group");
      group.setLastname("Developers");

      Member groupMember = new Member();
      groupMember.setId(10L);
      groupMember.setUser(group);
      groupMember.setProject(publicProject);
      groupMember.setRoles(Collections.singletonList(developerRole));

      MembershipDto dto = projectService.toMembershipDto(groupMember);

      assertNull(dto.getUser());
      assertNotNull(dto.getGroup());
      assertEquals(group.getId(), dto.getGroup().getId());
      assertEquals("Developers", dto.getGroup().getName());
    }

    @Test
    @DisplayName("Convert version to DTO")
    void convertVersionToDto() {
      VersionDto dto = projectService.toVersionDto(version);

      assertEquals(version.getId(), dto.getId());
      assertEquals(version.getName(), dto.getName());
      assertEquals(version.getDescription(), dto.getDescription());
      assertEquals(version.getStatus(), dto.getStatus());
      assertEquals(version.getSharing(), dto.getSharing());
      assertEquals(version.getDueDate(), dto.getDueDate());
      assertNotNull(dto.getProject());
      assertEquals(publicProject.getId(), dto.getProject().getId());
    }

    @Test
    @DisplayName("Convert version without project entity to DTO")
    void convertVersionWithoutProjectEntityToDto() {
      Version versionWithoutProject = new Version();
      versionWithoutProject.setId(2L);
      versionWithoutProject.setName("2.0.0");
      versionWithoutProject.setProjectId(publicProject.getId());

      when(projectRepository.findById(publicProject.getId()))
          .thenReturn(Optional.of(publicProject));

      VersionDto dto = projectService.toVersionDto(versionWithoutProject);

      assertEquals(versionWithoutProject.getId(), dto.getId());
      assertNotNull(dto.getProject());
      assertEquals(publicProject.getId(), dto.getProject().getId());
    }
  }

  @Nested
  @DisplayName("Count Memberships Tests")
  class CountMembershipsTests {

    @Test
    @DisplayName("Count project memberships")
    void countProjectMemberships() {
      when(memberRepository.countByProjectId(publicProject.getId())).thenReturn(5L);

      long count = projectService.countProjectMemberships(publicProject);

      assertEquals(5L, count);
    }
  }
}
