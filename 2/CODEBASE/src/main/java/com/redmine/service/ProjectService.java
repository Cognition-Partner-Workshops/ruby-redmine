package com.redmine.service;

import com.redmine.exception.ForbiddenException;
import com.redmine.exception.ResourceNotFoundException;
import com.redmine.model.dto.MembershipDto;
import com.redmine.model.dto.ProjectDto;
import com.redmine.model.dto.VersionDto;
import com.redmine.model.entity.Member;
import com.redmine.model.entity.Project;
import com.redmine.model.entity.User;
import com.redmine.model.entity.Version;
import com.redmine.repository.MemberRepository;
import com.redmine.repository.ProjectRepository;
import com.redmine.repository.VersionRepository;
import com.redmine.security.AuthorizationService;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

  private static final Logger log = LoggerFactory.getLogger(ProjectService.class);

  private final ProjectRepository projectRepository;
  private final MemberRepository memberRepository;
  private final VersionRepository versionRepository;
  private final AuthorizationService authorizationService;

  @Value("${redmine.api.default-limit:25}")
  private int defaultLimit;

  @Value("${redmine.api.max-limit:100}")
  private int maxLimit;

  public ProjectService(
      ProjectRepository projectRepository,
      MemberRepository memberRepository,
      VersionRepository versionRepository,
      AuthorizationService authorizationService) {
    this.projectRepository = projectRepository;
    this.memberRepository = memberRepository;
    this.versionRepository = versionRepository;
    this.authorizationService = authorizationService;
  }

  @Transactional(readOnly = true)
  public Page<Project> findVisibleProjects(User user, Integer status, int offset, int limit) {
    int effectiveLimit = Math.min(limit > 0 ? limit : defaultLimit, maxLimit);
    int page = offset / effectiveLimit;
    Pageable pageable = PageRequest.of(page, effectiveLimit);

    if (user != null && user.isAdmin()) {
      if (status != null) {
        return projectRepository.findByStatus(status, pageable);
      }
      return projectRepository.findAllSorted(pageable);
    }

    if (user == null) {
      if (status != null) {
        return projectRepository.findPublicByStatus(status, pageable);
      }
      return projectRepository.findAllPublicSorted(pageable);
    }

    List<Long> memberProjectIds = authorizationService.getUserMemberProjectIds(user);
    if (memberProjectIds.isEmpty()) {
      if (status != null) {
        return projectRepository.findPublicByStatus(status, pageable);
      }
      return projectRepository.findAllPublicSorted(pageable);
    }

    if (status != null) {
      return projectRepository.findVisibleByStatus(status, memberProjectIds, pageable);
    }
    return projectRepository.findAllVisibleSorted(memberProjectIds, pageable);
  }

  @Transactional(readOnly = true)
  public Project findById(Long id, User user) {
    Project project =
        projectRepository
            .findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Project", id));

    if (!authorizationService.canViewProject(user, project)) {
      throw new ForbiddenException("No permission to view this project");
    }

    return project;
  }

  @Transactional(readOnly = true)
  public Project findByIdentifier(String identifier, User user) {
    Project project =
        projectRepository
            .findByIdentifier(identifier)
            .orElseThrow(
                () -> new ResourceNotFoundException("Project with identifier: " + identifier));

    if (!authorizationService.canViewProject(user, project)) {
      throw new ForbiddenException("No permission to view this project");
    }

    return project;
  }

  @Transactional(readOnly = true)
  public Project findByIdOrIdentifier(String idOrIdentifier, User user) {
    try {
      Long id = Long.parseLong(idOrIdentifier);
      return findById(id, user);
    } catch (NumberFormatException e) {
      return findByIdentifier(idOrIdentifier, user);
    }
  }

  @Transactional(readOnly = true)
  public List<Member> findProjectMemberships(Project project, User user, int offset, int limit) {
    if (!authorizationService.canViewProject(user, project)) {
      throw new ForbiddenException("No permission to view this project");
    }

    List<Member> allMembers = memberRepository.findByProjectIdWithRoles(project.getId());

    int effectiveLimit = Math.min(limit > 0 ? limit : defaultLimit, maxLimit);
    int start = Math.min(offset, allMembers.size());
    int end = Math.min(start + effectiveLimit, allMembers.size());

    return allMembers.subList(start, end);
  }

  @Transactional(readOnly = true)
  public long countProjectMemberships(Project project) {
    return memberRepository.countByProjectId(project.getId());
  }

  @Transactional(readOnly = true)
  public List<Version> findProjectVersions(Project project, User user) {
    if (!authorizationService.canViewProject(user, project)) {
      throw new ForbiddenException("No permission to view this project");
    }

    return versionRepository.findByProjectIdSorted(project.getId());
  }

  public ProjectDto toDto(Project project) {
    ProjectDto dto = new ProjectDto();
    dto.setId(project.getId());
    dto.setName(project.getName());
    dto.setIdentifier(project.getIdentifier());
    dto.setDescription(project.getDescription());
    dto.setHomepage(project.getHomepage());
    dto.setStatus(project.getStatus());
    dto.setIsPublic(project.isPublic());
    dto.setInheritMembers(project.isInheritMembers());
    dto.setCreatedOn(project.getCreatedOn());
    dto.setUpdatedOn(project.getUpdatedOn());

    if (project.getParentId() != null) {
      projectRepository
          .findById(project.getParentId())
          .ifPresent(
              parent -> dto.setParent(new ProjectDto.ParentRef(parent.getId(), parent.getName())));
    }

    return dto;
  }

  public MembershipDto toMembershipDto(Member member) {
    MembershipDto dto = new MembershipDto();
    dto.setId(member.getId());

    if (member.getProject() != null) {
      dto.setProject(
          new MembershipDto.ProjectRef(member.getProject().getId(), member.getProject().getName()));
    } else if (member.getProjectId() != null) {
      projectRepository
          .findById(member.getProjectId())
          .ifPresent(
              project ->
                  dto.setProject(new MembershipDto.ProjectRef(project.getId(), project.getName())));
    }

    if (member.getUser() != null) {
      User user = member.getUser();
      if ("Group".equals(user.getType())) {
        dto.setGroup(new MembershipDto.GroupRef(user.getId(), user.getLastname()));
      } else {
        dto.setUser(new MembershipDto.UserRef(user.getId(), user.getFullName()));
      }
    }

    List<MembershipDto.RoleRef> roleRefs =
        member.getRoles().stream()
            .map(role -> new MembershipDto.RoleRef(role.getId(), role.getName()))
            .collect(Collectors.toList());
    dto.setRoles(roleRefs);

    return dto;
  }

  public VersionDto toVersionDto(Version version) {
    VersionDto dto = new VersionDto();
    dto.setId(version.getId());
    dto.setName(version.getName());
    dto.setDescription(version.getDescription());
    dto.setStatus(version.getStatus());
    dto.setSharing(version.getSharing());
    dto.setDueDate(version.getDueDate());
    dto.setWikiPageTitle(version.getWikiPageTitle());
    dto.setCreatedOn(version.getCreatedOn());
    dto.setUpdatedOn(version.getUpdatedOn());

    if (version.getProject() != null) {
      dto.setProject(
          new VersionDto.ProjectRef(version.getProject().getId(), version.getProject().getName()));
    } else if (version.getProjectId() != null) {
      projectRepository
          .findById(version.getProjectId())
          .ifPresent(
              project ->
                  dto.setProject(new VersionDto.ProjectRef(project.getId(), project.getName())));
    }

    return dto;
  }
}
