package com.redmine.model.dto;

public class DocumentResponse {

  private DocumentDto document;

  public DocumentResponse() {}

  public DocumentResponse(DocumentDto document) {
    this.document = document;
  }

  public DocumentDto getDocument() {
    return document;
  }

  public void setDocument(DocumentDto document) {
    this.document = document;
  }
}
