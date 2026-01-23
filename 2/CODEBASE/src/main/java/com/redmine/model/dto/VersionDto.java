package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.time.LocalDate;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class VersionDto {

  private Long id;
  private ProjectRef project;
  private String name;
  private String description;
  private String status;
  private String sharing;

  @JsonProperty("due_date")
  private LocalDate dueDate;

  @JsonProperty("wiki_page_title")
  private String wikiPageTitle;

  @JsonProperty("created_on")
  private Instant createdOn;

  @JsonProperty("updated_on")
  private Instant updatedOn;

  public VersionDto() {}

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

  public LocalDate getDueDate() {
    return dueDate;
  }

  public void setDueDate(LocalDate dueDate) {
    this.dueDate = dueDate;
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
}
