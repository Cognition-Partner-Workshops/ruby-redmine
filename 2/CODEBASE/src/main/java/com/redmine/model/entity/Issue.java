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
@Table(name = "issues")
public class Issue {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "tracker_id", nullable = false)
  private Long trackerId;

  @Column(name = "project_id", nullable = false)
  private Long projectId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", insertable = false, updatable = false)
  private Project project;

  @Column(nullable = false, length = 255)
  private String subject;

  @Column(columnDefinition = "TEXT")
  private String description;

  @Column(name = "due_date")
  private LocalDate dueDate;

  @Column(name = "category_id")
  private Long categoryId;

  @Column(name = "status_id", nullable = false)
  private Long statusId;

  @Column(name = "assigned_to_id")
  private Long assignedToId;

  @Column(name = "priority_id", nullable = false)
  private Long priorityId;

  @Column(name = "fixed_version_id")
  private Long fixedVersionId;

  @Column(name = "author_id", nullable = false)
  private Long authorId;

  @Column(name = "lock_version", nullable = false)
  private Integer lockVersion = 0;

  @Column(name = "created_on")
  private Instant createdOn;

  @Column(name = "updated_on")
  private Instant updatedOn;

  @Column(name = "start_date")
  private LocalDate startDate;

  @Column(name = "done_ratio", nullable = false)
  private Integer doneRatio = 0;

  @Column(name = "estimated_hours")
  private Double estimatedHours;

  @Column(name = "parent_id")
  private Long parentId;

  @Column(name = "root_id")
  private Long rootId;

  @Column(name = "lft")
  private Integer lft;

  @Column(name = "rgt")
  private Integer rgt;

  @Column(name = "is_private", nullable = false)
  private boolean isPrivate = false;

  @Column(name = "closed_on")
  private Instant closedOn;

  public Issue() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getTrackerId() {
    return trackerId;
  }

  public void setTrackerId(Long trackerId) {
    this.trackerId = trackerId;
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

  public String getSubject() {
    return subject;
  }

  public void setSubject(String subject) {
    this.subject = subject;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public LocalDate getDueDate() {
    return dueDate;
  }

  public void setDueDate(LocalDate dueDate) {
    this.dueDate = dueDate;
  }

  public Long getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(Long categoryId) {
    this.categoryId = categoryId;
  }

  public Long getStatusId() {
    return statusId;
  }

  public void setStatusId(Long statusId) {
    this.statusId = statusId;
  }

  public Long getAssignedToId() {
    return assignedToId;
  }

  public void setAssignedToId(Long assignedToId) {
    this.assignedToId = assignedToId;
  }

  public Long getPriorityId() {
    return priorityId;
  }

  public void setPriorityId(Long priorityId) {
    this.priorityId = priorityId;
  }

  public Long getFixedVersionId() {
    return fixedVersionId;
  }

  public void setFixedVersionId(Long fixedVersionId) {
    this.fixedVersionId = fixedVersionId;
  }

  public Long getAuthorId() {
    return authorId;
  }

  public void setAuthorId(Long authorId) {
    this.authorId = authorId;
  }

  public Integer getLockVersion() {
    return lockVersion;
  }

  public void setLockVersion(Integer lockVersion) {
    this.lockVersion = lockVersion;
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

  public LocalDate getStartDate() {
    return startDate;
  }

  public void setStartDate(LocalDate startDate) {
    this.startDate = startDate;
  }

  public Integer getDoneRatio() {
    return doneRatio;
  }

  public void setDoneRatio(Integer doneRatio) {
    this.doneRatio = doneRatio;
  }

  public Double getEstimatedHours() {
    return estimatedHours;
  }

  public void setEstimatedHours(Double estimatedHours) {
    this.estimatedHours = estimatedHours;
  }

  public Long getParentId() {
    return parentId;
  }

  public void setParentId(Long parentId) {
    this.parentId = parentId;
  }

  public Long getRootId() {
    return rootId;
  }

  public void setRootId(Long rootId) {
    this.rootId = rootId;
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

  public boolean isPrivate() {
    return isPrivate;
  }

  public void setPrivate(boolean isPrivate) {
    this.isPrivate = isPrivate;
  }

  public Instant getClosedOn() {
    return closedOn;
  }

  public void setClosedOn(Instant closedOn) {
    this.closedOn = closedOn;
  }
}
