package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.ArrayList;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class MembershipDto {

  private Long id;
  private ProjectRef project;
  private UserRef user;
  private GroupRef group;
  private List<RoleRef> roles = new ArrayList<>();

  public MembershipDto() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public ProjectRef getProject() {
    return project;
  }

  public void setProject(ProjectRef project) {
    this.project = project;
  }

  public UserRef getUser() {
    return user;
  }

  public void setUser(UserRef user) {
    this.user = user;
  }

  public GroupRef getGroup() {
    return group;
  }

  public void setGroup(GroupRef group) {
    this.group = group;
  }

  public List<RoleRef> getRoles() {
    return roles;
  }

  public void setRoles(List<RoleRef> roles) {
    this.roles = roles;
  }

  public static class ProjectRef {
    private Long id;
    private String name;

    public ProjectRef() {}

    public ProjectRef(Long id, String name) {
      this.id = id;
      this.name = name;
    }

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }

  public static class UserRef {
    private Long id;
    private String name;

    public UserRef() {}

    public UserRef(Long id, String name) {
      this.id = id;
      this.name = name;
    }

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }

  public static class GroupRef {
    private Long id;
    private String name;

    public GroupRef() {}

    public GroupRef(Long id, String name) {
      this.id = id;
      this.name = name;
    }

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }

  public static class RoleRef {
    private Long id;
    private String name;

    public RoleRef() {}

    public RoleRef(Long id, String name) {
      this.id = id;
      this.name = name;
    }

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }
}
