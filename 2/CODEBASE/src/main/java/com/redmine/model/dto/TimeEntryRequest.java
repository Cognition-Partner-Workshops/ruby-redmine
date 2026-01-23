package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public class TimeEntryRequest {

  @JsonProperty("project_id")
  private Long projectId;

  @JsonProperty("issue_id")
  private Long issueId;

  @JsonProperty("user_id")
  private Long userId;

  @JsonProperty("activity_id")
  @NotNull(message = "Activity cannot be blank")
  private Long activityId;

  @NotNull(message = "Hours cannot be blank")
  @DecimalMin(value = "0.0", message = "Hours is invalid")
  @DecimalMax(value = "999.0", message = "Hours is invalid")
  private BigDecimal hours;

  @Size(max = 1024, message = "Comments is too long")
  private String comments;

  @JsonProperty("spent_on")
  @NotNull(message = "Spent on cannot be blank")
  private LocalDate spentOn;

  public TimeEntryRequest() {}

  public Long getProjectId() {
    return projectId;
  }

  public void setProjectId(Long projectId) {
    this.projectId = projectId;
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
  }
}
