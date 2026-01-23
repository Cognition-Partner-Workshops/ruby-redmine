package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "projects_webhooks")
@IdClass(ProjectWebhook.ProjectWebhookId.class)
public class ProjectWebhook {

  @Id
  @Column(name = "project_id")
  private Long projectId;

  @Id
  @Column(name = "webhook_id")
  private Long webhookId;

  public ProjectWebhook() {}

  public ProjectWebhook(Long projectId, Long webhookId) {
    this.projectId = projectId;
    this.webhookId = webhookId;
  }

  public Long getProjectId() {
    return projectId;
  }

  public void setProjectId(Long projectId) {
    this.projectId = projectId;
  }

  public Long getWebhookId() {
    return webhookId;
  }

  public void setWebhookId(Long webhookId) {
    this.webhookId = webhookId;
  }

  public static class ProjectWebhookId implements Serializable {
    private Long projectId;
    private Long webhookId;

    public ProjectWebhookId() {}

    public ProjectWebhookId(Long projectId, Long webhookId) {
      this.projectId = projectId;
      this.webhookId = webhookId;
    }

    public Long getProjectId() {
      return projectId;
    }

    public void setProjectId(Long projectId) {
      this.projectId = projectId;
    }

    public Long getWebhookId() {
      return webhookId;
    }

    public void setWebhookId(Long webhookId) {
      this.webhookId = webhookId;
    }

    @Override
    public boolean equals(Object o) {
      if (this == o) return true;
      if (o == null || getClass() != o.getClass()) return false;
      ProjectWebhookId that = (ProjectWebhookId) o;
      return Objects.equals(projectId, that.projectId) && Objects.equals(webhookId, that.webhookId);
    }

    @Override
    public int hashCode() {
      return Objects.hash(projectId, webhookId);
    }
  }
}
