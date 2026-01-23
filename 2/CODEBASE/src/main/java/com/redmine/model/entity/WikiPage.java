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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "wiki_pages")
public class WikiPage {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "wiki_id", nullable = false)
  private Long wikiId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "wiki_id", insertable = false, updatable = false)
  private Wiki wiki;

  @Column(nullable = false, length = 255)
  private String title;

  @Column(name = "parent_id")
  private Long parentId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "parent_id", insertable = false, updatable = false)
  private WikiPage parent;

  @Column(name = "protected", nullable = false)
  private boolean protectedPage = false;

  @Column(name = "created_on", nullable = false)
  private Instant createdOn;

  @OneToOne(mappedBy = "page", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
  private WikiContent content;

  public WikiPage() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getWikiId() {
    return wikiId;
  }

  public void setWikiId(Long wikiId) {
    this.wikiId = wikiId;
  }

  public Wiki getWiki() {
    return wiki;
  }

  public void setWiki(Wiki wiki) {
    this.wiki = wiki;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = Wiki.titleize(title);
  }

  public Long getParentId() {
    return parentId;
  }

  public void setParentId(Long parentId) {
    this.parentId = parentId;
  }

  public WikiPage getParent() {
    return parent;
  }

  public void setParent(WikiPage parent) {
    this.parent = parent;
  }

  public boolean isProtectedPage() {
    return protectedPage;
  }

  public void setProtectedPage(boolean protectedPage) {
    this.protectedPage = protectedPage;
  }

  public Instant getCreatedOn() {
    return createdOn;
  }

  public void setCreatedOn(Instant createdOn) {
    this.createdOn = createdOn;
  }

  public WikiContent getContent() {
    return content;
  }

  public void setContent(WikiContent content) {
    this.content = content;
    if (content != null) {
      content.setPage(this);
    }
  }

  public String getPrettyTitle() {
    return title != null ? title.replace('_', ' ') : null;
  }

  public String getText() {
    return content != null ? content.getText() : null;
  }

  public Instant getUpdatedOn() {
    return content != null ? content.getUpdatedOn() : null;
  }

  public Integer getVersion() {
    return content != null ? content.getVersion() : null;
  }

  public Project getProject() {
    return wiki != null ? wiki.getProject() : null;
  }

  public Long getProjectId() {
    return wiki != null ? wiki.getProjectId() : null;
  }

  public boolean isEditableBy(User user) {
    if (user == null) {
      return false;
    }
    if (user.isAdmin()) {
      return true;
    }
    return !protectedPage;
  }
}
