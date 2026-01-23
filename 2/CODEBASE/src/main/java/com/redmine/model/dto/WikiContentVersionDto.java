package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class WikiContentVersionDto {

  private Integer version;
  private AuthorRef author;
  private String comments;

  @JsonProperty("updated_on")
  private Instant updatedOn;

  public WikiContentVersionDto() {}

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

  public Instant getUpdatedOn() {
    return updatedOn;
  }

  public void setUpdatedOn(Instant updatedOn) {
    this.updatedOn = updatedOn;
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
}
