package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class TimeEntryDto {

  private Long id;
  private ProjectRef project;
  private IssueRef issue;
  private UserRef user;
  private ActivityRef activity;
  private BigDecimal hours;
  private String comments;

  @JsonProperty("spent_on")
  private LocalDate spentOn;

  @JsonProperty("created_on")
  private Instant createdOn;

  @JsonProperty("updated_on")
  private Instant updatedOn;

  public TimeEntryDto() {}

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

  public IssueRef getIssue() {
    return issue;
  }

  public void setIssue(IssueRef issue) {
    this.issue = issue;
  }

  public UserRef getUser() {
    return user;
  }

  public void setUser(UserRef user) {
    this.user = user;
  }

  public ActivityRef getActivity() {
    return activity;
  }

  public void setActivity(ActivityRef activity) {
    this.activity = activity;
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

  public static class IssueRef {
    private Long id;

    public IssueRef() {}

    public IssueRef(Long id) {
      this.id = id;
    }

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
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

  public static class ActivityRef {
    private Long id;
    private String name;

    public ActivityRef() {}

    public ActivityRef(Long id, String name) {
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
