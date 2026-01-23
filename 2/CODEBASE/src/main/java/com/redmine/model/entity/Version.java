package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "versions")
public class Version {

  public static final String STATUS_OPEN = "open";
  public static final String STATUS_LOCKED = "locked";
  public static final String STATUS_CLOSED = "closed";

  public static final String SHARING_NONE = "none";
  public static final String SHARING_DESCENDANTS = "descendants";
  public static final String SHARING_HIERARCHY = "hierarchy";
  public static final String SHARING_TREE = "tree";
  public static final String SHARING_SYSTEM = "system";

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 60)
  private String name;

  @Column(length = 255)
  private String description;

  @Column(name = "project_id", nullable = false)
  private Long projectId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", insertable = false, updatable = false)
  private Project project;

  @Column(name = "effective_date")
  private LocalDate effectiveDate;

  @Column(nullable = false, length = 30)
  private String status = STATUS_OPEN;

  @Column(nullable = false, length = 30)
  private String sharing = SHARING_NONE;

  @Column(name = "wiki_page_title", length = 255)
  private String wikiPageTitle;

  @Column(name = "created_on")
  private Instant createdOn;

  @Column(name = "updated_on")
  private Instant updatedOn;

  public Version() {}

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

  public Long getProjectId() {
    return projectId;
  }

  public void setProjectId(Long projectId) {
    this.projectId = projectId;
  }

  public Project getProject() {
    return project;
  }

  public void setProject(Project project) {
    this.project = project;
    if (project != null) {
      this.projectId = project.getId();
    }
  }

  public LocalDate getEffectiveDate() {
    return effectiveDate;
  }

  public void setEffectiveDate(LocalDate effectiveDate) {
    this.effectiveDate = effectiveDate;
  }

  public LocalDate getDueDate() {
    return effectiveDate;
  }

  public String getStatus() {
    return status;
  }

  public void setStatus(String status) {
    this.status = status;
  }

  public String getSharing() {
    return sharing;
  }

  public void setSharing(String sharing) {
    this.sharing = sharing;
  }

  public String getWikiPageTitle() {
    return wikiPageTitle;
  }

  public void setWikiPageTitle(String wikiPageTitle) {
    this.wikiPageTitle = wikiPageTitle;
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

  public boolean isOpen() {
    return STATUS_OPEN.equals(status);
  }

  public boolean isClosed() {
    return STATUS_CLOSED.equals(status);
  }

  public boolean isLocked() {
    return STATUS_LOCKED.equals(status);
  }

  public boolean isShared() {
    return !SHARING_NONE.equals(sharing);
  }
}
