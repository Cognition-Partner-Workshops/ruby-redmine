package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class TimeEntryListResponse {

  @JsonProperty("time_entries")
  private List<TimeEntryDto> timeEntries;

  @JsonProperty("total_count")
  private long totalCount;

  private int offset;

  private int limit;

  public TimeEntryListResponse() {}

  public TimeEntryListResponse(
      List<TimeEntryDto> timeEntries, long totalCount, int offset, int limit) {
    this.timeEntries = timeEntries;
    this.totalCount = totalCount;
    this.offset = offset;
    this.limit = limit;
  }

  public List<TimeEntryDto> getTimeEntries() {
    return timeEntries;
  }

  public void setTimeEntries(List<TimeEntryDto> timeEntries) {
    this.timeEntries = timeEntries;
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
