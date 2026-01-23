package com.redmine.event;

import com.redmine.model.dto.TimeEntryDto;

public class TimeEntryEvent {

  public enum EventType {
    CREATED("time_entry.created"),
    UPDATED("time_entry.updated"),
    DELETED("time_entry.deleted");

    private final String eventName;

    EventType(String eventName) {
      this.eventName = eventName;
    }

    public String getEventName() {
      return eventName;
    }
  }

  private final EventType eventType;
  private final TimeEntryDto timeEntry;
  private final Long projectId;
  private final String correlationId;

  public TimeEntryEvent(
      EventType eventType, TimeEntryDto timeEntry, Long projectId, String correlationId) {
    this.eventType = eventType;
    this.timeEntry = timeEntry;
    this.projectId = projectId;
    this.correlationId = correlationId;
  }

  public EventType getEventType() {
    return eventType;
  }

  public TimeEntryDto getTimeEntry() {
    return timeEntry;
  }

  public Long getProjectId() {
    return projectId;
  }

  public String getCorrelationId() {
    return correlationId;
  }

  public String getEventName() {
    return eventType.getEventName();
  }
}
