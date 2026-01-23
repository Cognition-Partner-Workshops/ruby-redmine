package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

@Entity
@Table(name = "wiki_content_versions")
public class WikiContentVersion {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "wiki_content_id", nullable = false)
  private Long wikiContentId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "wiki_content_id", insertable = false, updatable = false)
  private WikiContent wikiContent;

  @Column(name = "page_id", nullable = false)
  private Long pageId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "page_id", insertable = false, updatable = false)
  private WikiPage page;

  @Column(name = "author_id")
  private Long authorId;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "author_id", insertable = false, updatable = false)
  private User author;

  @Column(columnDefinition = "VARBINARY(10485760)")
  private byte[] data;

  @Column(length = 6)
  private String compression = "";

  @Column(length = 1024)
  private String comments;

  @Column(nullable = false)
  private Integer version;

  @Column(name = "updated_on", nullable = false)
  private Instant updatedOn;

  public WikiContentVersion() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getWikiContentId() {
    return wikiContentId;
  }

  public void setWikiContentId(Long wikiContentId) {
    this.wikiContentId = wikiContentId;
  }

  public WikiContent getWikiContent() {
    return wikiContent;
  }

  public void setWikiContent(WikiContent wikiContent) {
    this.wikiContent = wikiContent;
    if (wikiContent != null) {
      this.wikiContentId = wikiContent.getId();
    }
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

  public byte[] getData() {
    return data;
  }

  public void setData(byte[] data) {
    this.data = data;
  }

  public String getCompression() {
    return compression;
  }

  public void setCompression(String compression) {
    this.compression = compression;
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

  public String getText() {
    if (data == null) {
      return null;
    }
    if ("gzip".equals(compression)) {
      try {
        Inflater inflater = new Inflater();
        ByteArrayInputStream bais = new ByteArrayInputStream(data);
        InflaterInputStream iis = new InflaterInputStream(bais, inflater);
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int len;
        while ((len = iis.read(buffer)) > 0) {
          baos.write(buffer, 0, len);
        }
        iis.close();
        return baos.toString(StandardCharsets.UTF_8);
      } catch (IOException e) {
        return new String(data, StandardCharsets.UTF_8);
      }
    }
    return new String(data, StandardCharsets.UTF_8);
  }

  public void setText(String text) {
    if (text == null) {
      this.data = null;
      this.compression = "";
      return;
    }
    this.data = text.getBytes(StandardCharsets.UTF_8);
    this.compression = "";
  }

  public void setTextCompressed(String text) {
    if (text == null) {
      this.data = null;
      this.compression = "";
      return;
    }
    try {
      ByteArrayOutputStream baos = new ByteArrayOutputStream();
      Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
      DeflaterOutputStream dos = new DeflaterOutputStream(baos, deflater);
      dos.write(text.getBytes(StandardCharsets.UTF_8));
      dos.close();
      this.data = baos.toByteArray();
      this.compression = "gzip";
    } catch (IOException e) {
      this.data = text.getBytes(StandardCharsets.UTF_8);
      this.compression = "";
    }
  }

  public Project getProject() {
    return page != null ? page.getProject() : null;
  }
}
