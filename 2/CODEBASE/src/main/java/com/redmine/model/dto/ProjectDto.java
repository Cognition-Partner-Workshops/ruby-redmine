package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProjectDto {

  private Long id;
  private String name;
  private String identifier;
  private String description;
  private String homepage;
  private Integer status;

  @JsonProperty("is_public")
  private Boolean isPublic;

  @JsonProperty("inherit_members")
  private Boolean inheritMembers;

  private ParentRef parent;

  @JsonProperty("created_on")
  private Instant createdOn;

  @JsonProperty("updated_on")
  private Instant updatedOn;

  public ProjectDto() {}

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

  public String getIdentifier() {
    return identifier;
  }

  public void setIdentifier(String identifier) {
    this.identifier = identifier;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public String getHomepage() {
    return homepage;
  }

  public void setHomepage(String homepage) {
    this.homepage = homepage;
  }

  public Integer getStatus() {
    return status;
  }

  public void setStatus(Integer status) {
    this.status = status;
  }

  public Boolean getIsPublic() {
    return isPublic;
  }

  public void setIsPublic(Boolean isPublic) {
    this.isPublic = isPublic;
  }

  public Boolean getInheritMembers() {
    return inheritMembers;
  }

  public void setInheritMembers(Boolean inheritMembers) {
    this.inheritMembers = inheritMembers;
  }

  public ParentRef getParent() {
    return parent;
  }

  public void setParent(ParentRef parent) {
    this.parent = parent;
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

  public static class ParentRef {
    private Long id;
    private String name;

    public ParentRef() {}

    public ParentRef(Long id, String name) {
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
