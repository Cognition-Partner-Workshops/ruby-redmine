package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class TimeEntryResponse {

  @JsonProperty("time_entry")
  private TimeEntryDto timeEntry;

  public TimeEntryResponse() {}

  public TimeEntryResponse(TimeEntryDto timeEntry) {
    this.timeEntry = timeEntry;
  }

  public TimeEntryDto getTimeEntry() {
    return timeEntry;
  }

  public void setTimeEntry(TimeEntryDto timeEntry) {
    this.timeEntry = timeEntry;
  }
}
