package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class WikiPageRequest {

  private String text;
  private String comments;
  private Integer version;

  @JsonProperty("parent_title")
  private String parentTitle;

  public WikiPageRequest() {}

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

  public String getParentTitle() {
    return parentTitle;
  }

  public void setParentTitle(String parentTitle) {
    this.parentTitle = parentTitle;
  }
}
