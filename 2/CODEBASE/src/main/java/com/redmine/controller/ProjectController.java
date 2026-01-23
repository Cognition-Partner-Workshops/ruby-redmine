package com.redmine.controller;

import com.redmine.model.dto.MembershipDto;
import com.redmine.model.dto.MembershipListResponse;
import com.redmine.model.dto.ProjectDto;
import com.redmine.model.dto.ProjectListResponse;
import com.redmine.model.dto.ProjectResponse;
import com.redmine.model.dto.VersionDto;
import com.redmine.model.dto.VersionListResponse;
import com.redmine.model.entity.Member;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.User;
import com.redmine.model.entity.Version;
import com.redmine.service.ProjectService;
import io.micrometer.core.annotation.Timed;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/projects")
public class ProjectController {

  private static final Logger log = LoggerFactory.getLogger(ProjectController.class);

  private final ProjectService projectService;

  public ProjectController(ProjectService projectService) {
    this.projectService = projectService;
  }

  @GetMapping({".json", ""})
  @Timed(value = "projects.list", description = "List projects")
  public ResponseEntity<ProjectListResponse> list(
      @RequestParam(required = false) Integer status,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "25") int limit,
      @AuthenticationPrincipal User user) {

    log.debug("Listing projects: status={}, offset={}, limit={}", status, offset, limit);

    Page<Project> page = projectService.findVisibleProjects(user, status, offset, limit);

    List<ProjectDto> dtos =
        page.getContent().stream().map(projectService::toDto).collect(Collectors.toList());

    return ResponseEntity.ok(new ProjectListResponse(dtos, page.getTotalElements(), offset, limit));
  }

  @GetMapping({"/{id}.json", "/{id}"})
  @Timed(value = "projects.show", description = "Show project")
  public ResponseEntity<ProjectResponse> show(
      @PathVariable String id, @AuthenticationPrincipal User user) {

    log.debug("Showing project: id={}", id);

    Project project = projectService.findByIdOrIdentifier(id, user);
    return ResponseEntity.ok(new ProjectResponse(projectService.toDto(project)));
  }

  @GetMapping({"/{id}/memberships.json", "/{id}/memberships"})
  @Timed(value = "projects.memberships", description = "List project memberships")
  public ResponseEntity<MembershipListResponse> memberships(
      @PathVariable String id,
      @RequestParam(defaultValue = "0") int offset,
      @RequestParam(defaultValue = "25") int limit,
      @AuthenticationPrincipal User user) {

    log.debug("Listing memberships for project: id={}, offset={}, limit={}", id, offset, limit);

    Project project = projectService.findByIdOrIdentifier(id, user);
    List<Member> members = projectService.findProjectMemberships(project, user, offset, limit);
    long totalCount = projectService.countProjectMemberships(project);

    List<MembershipDto> dtos =
        members.stream().map(projectService::toMembershipDto).collect(Collectors.toList());

    return ResponseEntity.ok(new MembershipListResponse(dtos, totalCount, offset, limit));
  }

  @GetMapping({"/{id}/versions.json", "/{id}/versions"})
  @Timed(value = "projects.versions", description = "List project versions")
  public ResponseEntity<VersionListResponse> versions(
      @PathVariable String id, @AuthenticationPrincipal User user) {

    log.debug("Listing versions for project: id={}", id);

    Project project = projectService.findByIdOrIdentifier(id, user);
    List<Version> versions = projectService.findProjectVersions(project, user);

    List<VersionDto> dtos =
        versions.stream().map(projectService::toVersionDto).collect(Collectors.toList());

    return ResponseEntity.ok(new VersionListResponse(dtos, dtos.size()));
  }
}
