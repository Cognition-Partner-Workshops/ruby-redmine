package com.redmine.model.entity;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

@Entity
@DiscriminatorValue("TimeEntryActivity")
public class TimeEntryActivity extends Enumeration {

  public TimeEntryActivity() {
    super();
  }
}
