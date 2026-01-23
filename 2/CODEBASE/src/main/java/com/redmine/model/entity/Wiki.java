package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "wikis")
public class Wiki {

  public static final int STATUS_ACTIVE = 1;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "project_id", nullable = false)
  private Long projectId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", insertable = false, updatable = false)
  private Project project;

  @Column(name = "start_page", nullable = false, length = 255)
  private String startPage;

  @Column(nullable = false)
  private int status = STATUS_ACTIVE;

  @OneToMany(mappedBy = "wiki", fetch = FetchType.LAZY)
  private List<WikiPage> pages = new ArrayList<>();

  public Wiki() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getProjectId() {
    return projectId;
  }

  public void setProjectId(Long projectId) {
    this.projectId = projectId;
  }

  public Project getProject() {
    return project;
  }

  public void setProject(Project project) {
    this.project = project;
  }

  public String getStartPage() {
    return startPage;
  }

  public void setStartPage(String startPage) {
    this.startPage = startPage;
  }

  public int getStatus() {
    return status;
  }

  public void setStatus(int status) {
    this.status = status;
  }

  public List<WikiPage> getPages() {
    return pages;
  }

  public void setPages(List<WikiPage> pages) {
    this.pages = pages;
  }

  public boolean isActive() {
    return status == STATUS_ACTIVE;
  }

  public static String titleize(String title) {
    if (title == null) {
      return null;
    }
    String result = title.replaceAll("\\s+", "_");
    result = result.replaceAll("[,./?;|:]", "");
    if (!result.isEmpty()) {
      result = result.substring(0, 1).toUpperCase() + result.substring(1);
    }
    return result;
  }
}
