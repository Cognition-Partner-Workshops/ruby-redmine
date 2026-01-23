package com.redmine.model.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "wiki_contents")
public class WikiContent {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "page_id", nullable = false)
  private Long pageId;

  @OneToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "page_id", insertable = false, updatable = false)
  private WikiPage page;

  @Column(name = "author_id")
  private Long authorId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "author_id", insertable = false, updatable = false)
  private User author;

  @Column(columnDefinition = "TEXT")
  private String text;

  @Column(length = 1024)
  private String comments;

  @Column(nullable = false)
  private Integer version = 1;

  @Column(name = "updated_on", nullable = false)
  private Instant updatedOn;

  @OneToMany(mappedBy = "wikiContent", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
  private List<WikiContentVersion> versions = new ArrayList<>();

  public WikiContent() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getPageId() {
    return pageId;
  }

  public void setPageId(Long pageId) {
    this.pageId = pageId;
  }

  public WikiPage getPage() {
    return page;
  }

  public void setPage(WikiPage page) {
    this.page = page;
    if (page != null) {
      this.pageId = page.getId();
    }
  }

  public Long getAuthorId() {
    return authorId;
  }

  public void setAuthorId(Long authorId) {
    this.authorId = authorId;
  }

  public User getAuthor() {
    return author;
  }

  public void setAuthor(User author) {
    this.author = author;
    if (author != null) {
      this.authorId = author.getId();
    }
  }

  public String getText() {
    return text;
  }

  public void setText(String text) {
    this.text = text;
  }

  public String getComments() {
    return comments;
  }

  public void setComments(String comments) {
    this.comments = comments;
  }

  public Integer getVersion() {
    return version;
  }

  public void setVersion(Integer version) {
    this.version = version;
  }

  public Instant getUpdatedOn() {
    return updatedOn;
  }

  public void setUpdatedOn(Instant updatedOn) {
    this.updatedOn = updatedOn;
  }

  public List<WikiContentVersion> getVersions() {
    return versions;
  }

  public void setVersions(List<WikiContentVersion> versions) {
    this.versions = versions;
  }

  public void incrementVersion() {
    this.version = (this.version == null ? 0 : this.version) + 1;
  }

  public Project getProject() {
    return page != null ? page.getProject() : null;
  }
}
