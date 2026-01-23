package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class VersionListResponse {

  @JsonProperty("versions")
  private List<VersionDto> versions;

  @JsonProperty("total_count")
  private long totalCount;

  public VersionListResponse() {}

  public VersionListResponse(List<VersionDto> versions, long totalCount) {
    this.versions = versions;
    this.totalCount = totalCount;
  }

  public List<VersionDto> getVersions() {
    return versions;
  }

  public void setVersions(List<VersionDto> versions) {
    this.versions = versions;
  }

  public long getTotalCount() {
    return totalCount;
  }

  public void setTotalCount(long totalCount) {
    this.totalCount = totalCount;
  }
}
