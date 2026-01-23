package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.WeekFields;
import java.util.Locale;

@Entity
@Table(name = "time_entries")
public class TimeEntry {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "project_id", nullable = false)
  private Long projectId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", insertable = false, updatable = false)
  private Project project;

  @Column(name = "issue_id")
  private Long issueId;

  @Column(name = "user_id", nullable = false)
  private Long userId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "user_id", insertable = false, updatable = false)
  private User user;

  @Column(name = "author_id")
  private Long authorId;

  @Column(name = "activity_id", nullable = false)
  private Long activityId;

  @Column(nullable = false, precision = 10, scale = 2)
  private BigDecimal hours;

  @Column(length = 1024)
  private String comments;

  @Column(name = "spent_on", nullable = false)
  private LocalDate spentOn;

  @Column(name = "tyear", nullable = false)
  private Integer tyear;

  @Column(name = "tmonth", nullable = false)
  private Integer tmonth;

  @Column(name = "tweek", nullable = false)
  private Integer tweek;

  @Column(name = "created_on", nullable = false)
  private Instant createdOn;

  @Column(name = "updated_on", nullable = false)
  private Instant updatedOn;

  public TimeEntry() {}

  @PrePersist
  public void prePersist() {
    Instant now = Instant.now();
    if (createdOn == null) {
      createdOn = now;
    }
    updatedOn = now;
    calculateDenormalizedFields();
  }

  @PreUpdate
  public void preUpdate() {
    updatedOn = Instant.now();
    calculateDenormalizedFields();
  }

  private void calculateDenormalizedFields() {
    if (spentOn != null) {
      tyear = spentOn.getYear();
      tmonth = spentOn.getMonthValue();
      tweek = spentOn.get(WeekFields.of(Locale.getDefault()).weekOfYear());
    }
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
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

  public Long getIssueId() {
    return issueId;
  }

  public void setIssueId(Long issueId) {
    this.issueId = issueId;
  }

  public Long getUserId() {
    return userId;
  }

  public void setUserId(Long userId) {
    this.userId = userId;
  }

  public User getUser() {
    return user;
  }

  public void setUser(User user) {
    this.user = user;
    if (user != null) {
      this.userId = user.getId();
    }
  }

  public Long getAuthorId() {
    return authorId;
  }

  public void setAuthorId(Long authorId) {
    this.authorId = authorId;
  }

  public Long getActivityId() {
    return activityId;
  }

  public void setActivityId(Long activityId) {
    this.activityId = activityId;
  }

  public BigDecimal getHours() {
    return hours;
  }

  public void setHours(BigDecimal hours) {
    this.hours = hours;
  }

  public String getComments() {
    return comments;
  }

  public void setComments(String comments) {
    this.comments = comments;
  }

  public LocalDate getSpentOn() {
    return spentOn;
  }

  public void setSpentOn(LocalDate spentOn) {
    this.spentOn = spentOn;
    calculateDenormalizedFields();
  }

  public Integer getTyear() {
    return tyear;
  }

  public void setTyear(Integer tyear) {
    this.tyear = tyear;
  }

  public Integer getTmonth() {
    return tmonth;
  }

  public void setTmonth(Integer tmonth) {
    this.tmonth = tmonth;
  }

  public Integer getTweek() {
    return tweek;
  }

  public void setTweek(Integer tweek) {
    this.tweek = tweek;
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
}
