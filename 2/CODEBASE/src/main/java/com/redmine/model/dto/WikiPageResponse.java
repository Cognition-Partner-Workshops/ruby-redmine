package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class WikiPageResponse {

  @JsonProperty("wiki_page")
  private WikiPageDto wikiPage;

  public WikiPageResponse() {}

  public WikiPageResponse(WikiPageDto wikiPage) {
    this.wikiPage = wikiPage;
  }

  public WikiPageDto getWikiPage() {
    return wikiPage;
  }

  public void setWikiPage(WikiPageDto wikiPage) {
    this.wikiPage = wikiPage;
  }
}
