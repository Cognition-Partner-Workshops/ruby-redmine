package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class ProjectListResponse {

  @JsonProperty("projects")
  private List<ProjectDto> projects;

  @JsonProperty("total_count")
  private long totalCount;

  private int offset;
  private int limit;

  public ProjectListResponse() {}

  public ProjectListResponse(List<ProjectDto> projects, long totalCount, int offset, int limit) {
    this.projects = projects;
    this.totalCount = totalCount;
    this.offset = offset;
    this.limit = limit;
  }

  public List<ProjectDto> getProjects() {
    return projects;
  }

  public void setProjects(List<ProjectDto> projects) {
    this.projects = projects;
  }

  public long getTotalCount() {
    return totalCount;
  }

  public void setTotalCount(long totalCount) {
    this.totalCount = totalCount;
  }

  public int getOffset() {
    return offset;
  }

  public void setOffset(int offset) {
    this.offset = offset;
  }

  public int getLimit() {
    return limit;
  }

  public void setLimit(int limit) {
    this.limit = limit;
  }
}
