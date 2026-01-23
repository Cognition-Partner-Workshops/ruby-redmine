package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "attachments")
public class Attachment {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "container_id")
  private Long containerId;

  @Column(name = "container_type", length = 30)
  private String containerType;

  @Column(nullable = false, length = 255)
  private String filename;

  @Column(name = "disk_filename", nullable = false, length = 255)
  private String diskFilename;

  @Column(nullable = false)
  private Long filesize = 0L;

  @Column(name = "content_type", length = 255)
  private String contentType;

  @Column(nullable = false, length = 64)
  private String digest;

  @Column(nullable = false)
  private Integer downloads = 0;

  @Column(name = "author_id")
  private Long authorId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "author_id", insertable = false, updatable = false)
  private User author;

  @Column(name = "created_on")
  private Instant createdOn;

  @Column(length = 255)
  private String description;

  public Attachment() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getContainerId() {
    return containerId;
  }

  public void setContainerId(Long containerId) {
    this.containerId = containerId;
  }

  public String getContainerType() {
    return containerType;
  }

  public void setContainerType(String containerType) {
    this.containerType = containerType;
  }

  public String getFilename() {
    return filename;
  }

  public void setFilename(String filename) {
    this.filename = filename;
  }

  public String getDiskFilename() {
    return diskFilename;
  }

  public void setDiskFilename(String diskFilename) {
    this.diskFilename = diskFilename;
  }

  public Long getFilesize() {
    return filesize;
  }

  public void setFilesize(Long filesize) {
    this.filesize = filesize;
  }

  public String getContentType() {
    return contentType;
  }

  public void setContentType(String contentType) {
    this.contentType = contentType;
  }

  public String getDigest() {
    return digest;
  }

  public void setDigest(String digest) {
    this.digest = digest;
  }

  public Integer getDownloads() {
    return downloads;
  }

  public void setDownloads(Integer downloads) {
    this.downloads = downloads;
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
  }

  public Instant getCreatedOn() {
    return createdOn;
  }

  public void setCreatedOn(Instant createdOn) {
    this.createdOn = createdOn;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public void incrementDownloads() {
    this.downloads = (this.downloads == null ? 0 : this.downloads) + 1;
  }

  public boolean isImage() {
    return contentType != null && contentType.startsWith("image/");
  }
}
