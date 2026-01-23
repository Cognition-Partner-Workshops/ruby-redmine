package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class MembershipListResponse {

  @JsonProperty("memberships")
  private List<MembershipDto> memberships;

  @JsonProperty("total_count")
  private long totalCount;

  private int offset;
  private int limit;

  public MembershipListResponse() {}

  public MembershipListResponse(
      List<MembershipDto> memberships, long totalCount, int offset, int limit) {
    this.memberships = memberships;
    this.totalCount = totalCount;
    this.offset = offset;
    this.limit = limit;
  }

  public List<MembershipDto> getMemberships() {
    return memberships;
  }

  public void setMemberships(List<MembershipDto> memberships) {
    this.memberships = memberships;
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
