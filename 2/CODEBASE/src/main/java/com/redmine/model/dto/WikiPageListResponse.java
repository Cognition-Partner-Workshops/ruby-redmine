package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class WikiPageListResponse {

  @JsonProperty("wiki_pages")
  private List<WikiPageSummaryDto> wikiPages;

  public WikiPageListResponse() {}

  public WikiPageListResponse(List<WikiPageSummaryDto> wikiPages) {
    this.wikiPages = wikiPages;
  }

  public List<WikiPageSummaryDto> getWikiPages() {
    return wikiPages;
  }

  public void setWikiPages(List<WikiPageSummaryDto> wikiPages) {
    this.wikiPages = wikiPages;
  }
}
