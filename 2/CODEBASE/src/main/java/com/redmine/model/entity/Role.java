package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "roles")
public class Role {

  public static final int BUILTIN_NON_MEMBER = 1;
  public static final int BUILTIN_ANONYMOUS = 2;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 255)
  private String name;

  @Column private Integer position;

  @Column private Boolean assignable;

  @Column private Integer builtin;

  @Column(columnDefinition = "text")
  private String permissions;

  @Column(name = "issues_visibility", length = 30)
  private String issuesVisibility;

  @Column(name = "time_entries_visibility", length = 30)
  private String timeEntriesVisibility;

  @Column(name = "users_visibility", length = 30)
  private String usersVisibility;

  @Column(name = "all_roles_managed", nullable = false)
  private boolean allRolesManaged = true;

  @Column(name = "settings", columnDefinition = "text")
  private String settings;

  public Role() {}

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

  public Integer getPosition() {
    return position;
  }

  public void setPosition(Integer position) {
    this.position = position;
  }

  public Boolean getAssignable() {
    return assignable;
  }

  public void setAssignable(Boolean assignable) {
    this.assignable = assignable;
  }

  public Integer getBuiltin() {
    return builtin;
  }

  public void setBuiltin(Integer builtin) {
    this.builtin = builtin;
  }

  public String getPermissions() {
    return permissions;
  }

  public void setPermissions(String permissions) {
    this.permissions = permissions;
  }

  public String getIssuesVisibility() {
    return issuesVisibility;
  }

  public void setIssuesVisibility(String issuesVisibility) {
    this.issuesVisibility = issuesVisibility;
  }

  public String getTimeEntriesVisibility() {
    return timeEntriesVisibility;
  }

  public void setTimeEntriesVisibility(String timeEntriesVisibility) {
    this.timeEntriesVisibility = timeEntriesVisibility;
  }

  public String getUsersVisibility() {
    return usersVisibility;
  }

  public void setUsersVisibility(String usersVisibility) {
    this.usersVisibility = usersVisibility;
  }

  public boolean isAllRolesManaged() {
    return allRolesManaged;
  }

  public void setAllRolesManaged(boolean allRolesManaged) {
    this.allRolesManaged = allRolesManaged;
  }

  public String getSettings() {
    return settings;
  }

  public void setSettings(String settings) {
    this.settings = settings;
  }

  public boolean hasPermission(String permission) {
    if (permissions == null || permissions.isBlank()) {
      return false;
    }
    Set<String> permissionSet = parsePermissions();
    return permissionSet.contains(permission) || permissionSet.contains(":" + permission);
  }

  private Set<String> parsePermissions() {
    Set<String> result = new HashSet<>();
    if (permissions == null) {
      return result;
    }
    String cleaned = permissions.replaceAll("[\\[\\]\\s]", "");
    String[] parts = cleaned.split(",");
    for (String part : parts) {
      String trimmed = part.trim();
      if (!trimmed.isEmpty()) {
        result.add(trimmed);
        if (trimmed.startsWith(":")) {
          result.add(trimmed.substring(1));
        }
      }
    }
    return result;
  }

  public boolean isBuiltinNonMember() {
    return builtin != null && builtin == BUILTIN_NON_MEMBER;
  }

  public boolean isBuiltinAnonymous() {
    return builtin != null && builtin == BUILTIN_ANONYMOUS;
  }
}
