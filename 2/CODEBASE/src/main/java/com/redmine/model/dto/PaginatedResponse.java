package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class PaginatedResponse<T> {

  private T data;

  @JsonProperty("total_count")
  private long totalCount;

  private int offset;

  private int limit;

  public PaginatedResponse() {}

  public PaginatedResponse(T data, long totalCount, int offset, int limit) {
    this.data = data;
    this.totalCount = totalCount;
    this.offset = offset;
    this.limit = limit;
  }

  public T getData() {
    return data;
  }

  public void setData(T data) {
    this.data = data;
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
