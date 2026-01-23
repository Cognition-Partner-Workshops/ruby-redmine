package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class ProjectResponse {

  @JsonProperty("project")
  private ProjectDto project;

  public ProjectResponse() {}

  public ProjectResponse(ProjectDto project) {
    this.project = project;
  }

  public ProjectDto getProject() {
    return project;
  }

  public void setProject(ProjectDto project) {
    this.project = project;
  }
}
