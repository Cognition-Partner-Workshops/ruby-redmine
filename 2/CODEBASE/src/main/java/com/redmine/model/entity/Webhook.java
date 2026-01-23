package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "webhooks")
public class Webhook {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 2083)
  private String url;

  @Column(name = "payload_url", length = 2083)
  private String payloadUrl;

  @Column(nullable = false)
  private boolean enabled = true;

  @Column(name = "all_projects", nullable = false)
  private boolean allProjects = false;

  @Column(name = "created_on")
  private Instant createdOn;

  @Column(name = "updated_on")
  private Instant updatedOn;

  public Webhook() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getUrl() {
    return url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getPayloadUrl() {
    return payloadUrl;
  }

  public void setPayloadUrl(String payloadUrl) {
    this.payloadUrl = payloadUrl;
  }

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public boolean isAllProjects() {
    return allProjects;
  }

  public void setAllProjects(boolean allProjects) {
    this.allProjects = allProjects;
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

  public String getEffectiveUrl() {
    return payloadUrl != null ? payloadUrl : url;
  }
}
