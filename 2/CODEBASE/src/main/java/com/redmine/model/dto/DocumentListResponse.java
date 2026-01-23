package com.redmine.model.dto;

import java.util.List;

public class DocumentListResponse {

  private List<DocumentDto> documents;

  @SuppressWarnings("unused")
  private long totalCount;

  @SuppressWarnings("unused")
  private int offset;

  @SuppressWarnings("unused")
  private int limit;

  public DocumentListResponse() {}

  public DocumentListResponse(List<DocumentDto> documents, long totalCount, int offset, int limit) {
    this.documents = documents;
    this.totalCount = totalCount;
    this.offset = offset;
    this.limit = limit;
  }

  public List<DocumentDto> getDocuments() {
    return documents;
  }

  public void setDocuments(List<DocumentDto> documents) {
    this.documents = documents;
  }

  public long getTotalCount() {
    return totalCount;
  }

  public void setTotalCount(long totalCount) {
    this.totalCount = totalCount;
  }

  public int getOffset() {
    return offset;
  }

  public void setOffset(int offset) {
    this.offset = offset;
  }

  public int getLimit() {
    return limit;
  }

  public void setLimit(int limit) {
    this.limit = limit;
  }
}
