package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "projects")
public class Project {

  public static final int STATUS_ACTIVE = 1;
  public static final int STATUS_CLOSED = 5;
  public static final int STATUS_ARCHIVED = 9;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 255)
  private String name;

  @Column(length = 65535)
  private String description;

  @Column(length = 255)
  private String homepage;

  @Column(name = "is_public", nullable = false)
  private boolean isPublic = true;

  @Column(name = "parent_id")
  private Long parentId;

  @Column(name = "created_on")
  private Instant createdOn;

  @Column(name = "updated_on")
  private Instant updatedOn;

  @Column(nullable = false, length = 255)
  private String identifier;

  @Column(nullable = false)
  private int status = STATUS_ACTIVE;

  @Column private Integer lft;

  @Column private Integer rgt;

  @Column(name = "inherit_members", nullable = false)
  private boolean inheritMembers = false;

  @Column(name = "default_version_id")
  private Long defaultVersionId;

  @Column(name = "default_assigned_to_id")
  private Long defaultAssignedToId;

  public Project() {}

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

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getHomepage() {
    return homepage;
  }

  public void setHomepage(String homepage) {
    this.homepage = homepage;
  }

  public boolean isPublic() {
    return isPublic;
  }

  public void setPublic(boolean isPublic) {
    this.isPublic = isPublic;
  }

  public Long getParentId() {
    return parentId;
  }

  public void setParentId(Long parentId) {
    this.parentId = parentId;
  }

  public Instant getCreatedOn() {
    return createdOn;
  }

  public void setCreatedOn(Instant createdOn) {
    this.createdOn = createdOn;
  }

  public Instant getUpdatedOn() {
    return updatedOn;
  }

  public void setUpdatedOn(Instant updatedOn) {
    this.updatedOn = updatedOn;
  }

  public String getIdentifier() {
    return identifier;
  }

  public void setIdentifier(String identifier) {
    this.identifier = identifier;
  }

  public int getStatus() {
    return status;
  }

  public void setStatus(int status) {
    this.status = status;
  }

  public boolean isActive() {
    return status == STATUS_ACTIVE;
  }

  public Integer getLft() {
    return lft;
  }

  public void setLft(Integer lft) {
    this.lft = lft;
  }

  public Integer getRgt() {
    return rgt;
  }

  public void setRgt(Integer rgt) {
    this.rgt = rgt;
  }

  public boolean isInheritMembers() {
    return inheritMembers;
  }

  public void setInheritMembers(boolean inheritMembers) {
    this.inheritMembers = inheritMembers;
  }

  public Long getDefaultVersionId() {
    return defaultVersionId;
  }

  public void setDefaultVersionId(Long defaultVersionId) {
    this.defaultVersionId = defaultVersionId;
  }

  public Long getDefaultAssignedToId() {
    return defaultAssignedToId;
  }

  public void setDefaultAssignedToId(Long defaultAssignedToId) {
    this.defaultAssignedToId = defaultAssignedToId;
  }
}
