package com.redmine.controller;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.redmine.model.dto.MembershipDto;
import com.redmine.model.dto.MembershipListResponse;
import com.redmine.model.dto.ProjectDto;
import com.redmine.model.dto.ProjectListResponse;
import com.redmine.model.dto.ProjectResponse;
import com.redmine.model.dto.VersionDto;
import com.redmine.model.dto.VersionListResponse;
import com.redmine.model.entity.Member;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.Role;
import com.redmine.model.entity.User;
import com.redmine.model.entity.Version;
import com.redmine.service.ProjectService;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class ProjectControllerTest {

  @Mock private ProjectService projectService;

  private ProjectController projectController;

  private Project publicProject;
  private Project privateProject;
  private ProjectDto publicProjectDto;
  private Member member;
  private MembershipDto membershipDto;
  private Version version;
  private VersionDto versionDto;
  private User regularUser;
  private Role developerRole;

  @BeforeEach
  void setUp() {
    projectController = new ProjectController(projectService);

    regularUser = new User();
    regularUser.setId(1L);
    regularUser.setLogin("developer");
    regularUser.setFirstname("John");
    regularUser.setLastname("Doe");

    publicProject = new Project();
    publicProject.setId(1L);
    publicProject.setName("Public Project");
    publicProject.setIdentifier("public-project");
    publicProject.setDescription("A public project");
    publicProject.setPublic(true);
    publicProject.setStatus(Project.STATUS_ACTIVE);
    publicProject.setCreatedOn(Instant.parse("2026-01-01T00:00:00Z"));
    publicProject.setUpdatedOn(Instant.parse("2026-01-15T00:00:00Z"));

    privateProject = new Project();
    privateProject.setId(2L);
    privateProject.setName("Private Project");
    privateProject.setIdentifier("private-project");
    privateProject.setPublic(false);
    privateProject.setStatus(Project.STATUS_ACTIVE);

    publicProjectDto = new ProjectDto();
    publicProjectDto.setId(1L);
    publicProjectDto.setName("Public Project");
    publicProjectDto.setIdentifier("public-project");
    publicProjectDto.setDescription("A public project");
    publicProjectDto.setIsPublic(true);
    publicProjectDto.setStatus(Project.STATUS_ACTIVE);
    publicProjectDto.setCreatedOn(Instant.parse("2026-01-01T00:00:00Z"));
    publicProjectDto.setUpdatedOn(Instant.parse("2026-01-15T00:00:00Z"));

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

    membershipDto = new MembershipDto();
    membershipDto.setId(1L);
    membershipDto.setProject(new MembershipDto.ProjectRef(1L, "Public Project"));
    membershipDto.setUser(new MembershipDto.UserRef(1L, "John Doe"));
    membershipDto.setRoles(Collections.singletonList(new MembershipDto.RoleRef(1L, "Developer")));

    version = new Version();
    version.setId(1L);
    version.setName("1.0.0");
    version.setDescription("First release");
    version.setProjectId(publicProject.getId());
    version.setProject(publicProject);
    version.setStatus(Version.STATUS_OPEN);
    version.setSharing(Version.SHARING_NONE);
    version.setEffectiveDate(LocalDate.of(2026, 3, 1));

    versionDto = new VersionDto();
    versionDto.setId(1L);
    versionDto.setName("1.0.0");
    versionDto.setDescription("First release");
    versionDto.setStatus("open");
    versionDto.setSharing("none");
    versionDto.setDueDate(LocalDate.of(2026, 3, 1));
    versionDto.setProject(new VersionDto.ProjectRef(1L, "Public Project"));
  }

  @Nested
  @DisplayName("List Projects Tests")
  class ListProjectsTests {

    @Test
    @DisplayName("List projects returns projects")
    void listProjectsReturnsProjects() {
      Page<Project> projectPage = new PageImpl<>(Collections.singletonList(publicProject));
      when(projectService.findVisibleProjects(regularUser, null, 0, 25)).thenReturn(projectPage);
      when(projectService.toDto(publicProject)).thenReturn(publicProjectDto);

      ResponseEntity<ProjectListResponse> response =
          projectController.list(null, 0, 25, regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(1, response.getBody().getProjects().size());
      assertEquals(1L, response.getBody().getTotalCount());
      assertEquals(0, response.getBody().getOffset());
      assertEquals(25, response.getBody().getLimit());
      assertEquals("Public Project", response.getBody().getProjects().get(0).getName());
    }

    @Test
    @DisplayName("List projects with status filter")
    void listProjectsWithStatusFilter() {
      Page<Project> projectPage = new PageImpl<>(Collections.singletonList(publicProject));
      when(projectService.findVisibleProjects(regularUser, Project.STATUS_ACTIVE, 0, 25))
          .thenReturn(projectPage);
      when(projectService.toDto(publicProject)).thenReturn(publicProjectDto);

      ResponseEntity<ProjectListResponse> response =
          projectController.list(Project.STATUS_ACTIVE, 0, 25, regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(1, response.getBody().getProjects().size());
      verify(projectService).findVisibleProjects(regularUser, Project.STATUS_ACTIVE, 0, 25);
    }

    @Test
    @DisplayName("List projects with pagination")
    void listProjectsWithPagination() {
      Page<Project> projectPage = new PageImpl<>(Collections.singletonList(publicProject));
      when(projectService.findVisibleProjects(regularUser, null, 10, 5)).thenReturn(projectPage);
      when(projectService.toDto(publicProject)).thenReturn(publicProjectDto);

      ResponseEntity<ProjectListResponse> response =
          projectController.list(null, 10, 5, regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(10, response.getBody().getOffset());
      assertEquals(5, response.getBody().getLimit());
      verify(projectService).findVisibleProjects(regularUser, null, 10, 5);
    }

    @Test
    @DisplayName("List projects for anonymous user")
    void listProjectsForAnonymousUser() {
      Page<Project> projectPage = new PageImpl<>(Collections.singletonList(publicProject));
      when(projectService.findVisibleProjects(null, null, 0, 25)).thenReturn(projectPage);
      when(projectService.toDto(publicProject)).thenReturn(publicProjectDto);

      ResponseEntity<ProjectListResponse> response = projectController.list(null, 0, 25, null);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(1, response.getBody().getProjects().size());
      verify(projectService).findVisibleProjects(null, null, 0, 25);
    }
  }

  @Nested
  @DisplayName("Show Project Tests")
  class ShowProjectTests {

    @Test
    @DisplayName("Show project by ID")
    void showProjectById() {
      when(projectService.findByIdOrIdentifier("1", regularUser)).thenReturn(publicProject);
      when(projectService.toDto(publicProject)).thenReturn(publicProjectDto);

      ResponseEntity<ProjectResponse> response = projectController.show("1", regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertNotNull(response.getBody().getProject());
      assertEquals(1L, response.getBody().getProject().getId());
      assertEquals("Public Project", response.getBody().getProject().getName());
      assertEquals("public-project", response.getBody().getProject().getIdentifier());
    }

    @Test
    @DisplayName("Show project by identifier")
    void showProjectByIdentifier() {
      when(projectService.findByIdOrIdentifier("public-project", regularUser))
          .thenReturn(publicProject);
      when(projectService.toDto(publicProject)).thenReturn(publicProjectDto);

      ResponseEntity<ProjectResponse> response =
          projectController.show("public-project", regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals("public-project", response.getBody().getProject().getIdentifier());
    }
  }

  @Nested
  @DisplayName("List Memberships Tests")
  class ListMembershipsTests {

    @Test
    @DisplayName("List project memberships")
    void listProjectMemberships() {
      when(projectService.findByIdOrIdentifier("1", regularUser)).thenReturn(publicProject);
      when(projectService.findProjectMemberships(publicProject, regularUser, 0, 25))
          .thenReturn(Collections.singletonList(member));
      when(projectService.countProjectMemberships(publicProject)).thenReturn(1L);
      when(projectService.toMembershipDto(member)).thenReturn(membershipDto);

      ResponseEntity<MembershipListResponse> response =
          projectController.memberships("1", 0, 25, regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(1, response.getBody().getMemberships().size());
      assertEquals(1L, response.getBody().getTotalCount());
      assertEquals(0, response.getBody().getOffset());
      assertEquals(25, response.getBody().getLimit());
      assertEquals(1L, response.getBody().getMemberships().get(0).getId());
    }

    @Test
    @DisplayName("List memberships with pagination")
    void listMembershipsWithPagination() {
      when(projectService.findByIdOrIdentifier("1", regularUser)).thenReturn(publicProject);
      when(projectService.findProjectMemberships(publicProject, regularUser, 5, 10))
          .thenReturn(Collections.singletonList(member));
      when(projectService.countProjectMemberships(publicProject)).thenReturn(15L);
      when(projectService.toMembershipDto(member)).thenReturn(membershipDto);

      ResponseEntity<MembershipListResponse> response =
          projectController.memberships("1", 5, 10, regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(5, response.getBody().getOffset());
      assertEquals(10, response.getBody().getLimit());
      assertEquals(15L, response.getBody().getTotalCount());
    }

    @Test
    @DisplayName("List memberships by project identifier")
    void listMembershipsByProjectIdentifier() {
      when(projectService.findByIdOrIdentifier("public-project", regularUser))
          .thenReturn(publicProject);
      when(projectService.findProjectMemberships(publicProject, regularUser, 0, 25))
          .thenReturn(Collections.singletonList(member));
      when(projectService.countProjectMemberships(publicProject)).thenReturn(1L);
      when(projectService.toMembershipDto(member)).thenReturn(membershipDto);

      ResponseEntity<MembershipListResponse> response =
          projectController.memberships("public-project", 0, 25, regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(1, response.getBody().getMemberships().size());
    }
  }

  @Nested
  @DisplayName("List Versions Tests")
  class ListVersionsTests {

    @Test
    @DisplayName("List project versions")
    void listProjectVersions() {
      when(projectService.findByIdOrIdentifier("1", regularUser)).thenReturn(publicProject);
      when(projectService.findProjectVersions(publicProject, regularUser))
          .thenReturn(Collections.singletonList(version));
      when(projectService.toVersionDto(version)).thenReturn(versionDto);

      ResponseEntity<VersionListResponse> response = projectController.versions("1", regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(1, response.getBody().getVersions().size());
      assertEquals(1, response.getBody().getTotalCount());
      assertEquals("1.0.0", response.getBody().getVersions().get(0).getName());
      assertEquals("First release", response.getBody().getVersions().get(0).getDescription());
    }

    @Test
    @DisplayName("List versions by project identifier")
    void listVersionsByProjectIdentifier() {
      when(projectService.findByIdOrIdentifier("public-project", regularUser))
          .thenReturn(publicProject);
      when(projectService.findProjectVersions(publicProject, regularUser))
          .thenReturn(Collections.singletonList(version));
      when(projectService.toVersionDto(version)).thenReturn(versionDto);

      ResponseEntity<VersionListResponse> response =
          projectController.versions("public-project", regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(1, response.getBody().getVersions().size());
    }

    @Test
    @DisplayName("List multiple versions")
    void listMultipleVersions() {
      Version version2 = new Version();
      version2.setId(2L);
      version2.setName("2.0.0");
      version2.setProjectId(publicProject.getId());

      VersionDto versionDto2 = new VersionDto();
      versionDto2.setId(2L);
      versionDto2.setName("2.0.0");

      when(projectService.findByIdOrIdentifier("1", regularUser)).thenReturn(publicProject);
      when(projectService.findProjectVersions(publicProject, regularUser))
          .thenReturn(Arrays.asList(version, version2));
      when(projectService.toVersionDto(version)).thenReturn(versionDto);
      when(projectService.toVersionDto(version2)).thenReturn(versionDto2);

      ResponseEntity<VersionListResponse> response = projectController.versions("1", regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(2, response.getBody().getVersions().size());
      assertEquals(2, response.getBody().getTotalCount());
    }

    @Test
    @DisplayName("List versions returns empty list when no versions")
    void listVersionsReturnsEmptyList() {
      when(projectService.findByIdOrIdentifier("1", regularUser)).thenReturn(publicProject);
      when(projectService.findProjectVersions(publicProject, regularUser))
          .thenReturn(Collections.emptyList());

      ResponseEntity<VersionListResponse> response = projectController.versions("1", regularUser);

      assertEquals(HttpStatus.OK, response.getStatusCode());
      assertNotNull(response.getBody());
      assertEquals(0, response.getBody().getVersions().size());
      assertEquals(0, response.getBody().getTotalCount());
    }
  }
}
