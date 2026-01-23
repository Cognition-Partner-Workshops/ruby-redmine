package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class WikiHistoryResponse {

  @JsonProperty("versions")
  private List<WikiContentVersionDto> versions;

  @JsonProperty("total_count")
  private long totalCount;

  private int offset;
  private int limit;

  public WikiHistoryResponse() {}

  public WikiHistoryResponse(
      List<WikiContentVersionDto> versions, long totalCount, int offset, int limit) {
    this.versions = versions;
    this.totalCount = totalCount;
    this.offset = offset;
    this.limit = limit;
  }

  public List<WikiContentVersionDto> getVersions() {
    return versions;
  }

  public void setVersions(List<WikiContentVersionDto> versions) {
    this.versions = versions;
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
