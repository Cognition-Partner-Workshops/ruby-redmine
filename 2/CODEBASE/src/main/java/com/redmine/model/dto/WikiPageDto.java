package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class WikiPageDto {

  private String title;
  private ParentRef parent;
  private String text;
  private Integer version;
  private AuthorRef author;
  private String comments;
  private ProjectRef project;

  @JsonProperty("created_on")
  private Instant createdOn;

  @JsonProperty("updated_on")
  private Instant updatedOn;

  private List<AttachmentDto> attachments;

  public WikiPageDto() {}

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public ParentRef getParent() {
    return parent;
  }

  public void setParent(ParentRef parent) {
    this.parent = parent;
  }

  public String getText() {
    return text;
  }

  public void setText(String text) {
    this.text = text;
  }

  public Integer getVersion() {
    return version;
  }

  public void setVersion(Integer version) {
    this.version = version;
  }

  public AuthorRef getAuthor() {
    return author;
  }

  public void setAuthor(AuthorRef author) {
    this.author = author;
  }

  public String getComments() {
    return comments;
  }

  public void setComments(String comments) {
    this.comments = comments;
  }

  public ProjectRef getProject() {
    return project;
  }

  public void setProject(ProjectRef project) {
    this.project = project;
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

  public List<AttachmentDto> getAttachments() {
    return attachments;
  }

  public void setAttachments(List<AttachmentDto> attachments) {
    this.attachments = attachments;
  }

  public static class ParentRef {
    private String title;

    public ParentRef() {}

    public ParentRef(String title) {
      this.title = title;
    }

    public String getTitle() {
      return title;
    }

    public void setTitle(String title) {
      this.title = title;
    }
  }

  public static class AuthorRef {
    private Long id;
    private String name;

    public AuthorRef() {}

    public AuthorRef(Long id, String name) {
      this.id = id;
      this.name = name;
    }

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }

  public static class ProjectRef {
    private Long id;
    private String name;

    public ProjectRef() {}

    public ProjectRef(Long id, String name) {
      this.id = id;
      this.name = name;
    }

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }
}
