package com.redmine.model.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.ArrayList;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ErrorResponse {

  private List<String> errors;

  public ErrorResponse() {
    this.errors = new ArrayList<>();
  }

  public ErrorResponse(List<String> errors) {
    this.errors = errors != null ? errors : new ArrayList<>();
  }

  public ErrorResponse(String error) {
    this.errors = new ArrayList<>();
    this.errors.add(error);
  }

  public List<String> getErrors() {
    return errors;
  }

  public void setErrors(List<String> errors) {
    this.errors = errors;
  }

  public void addError(String error) {
    if (this.errors == null) {
      this.errors = new ArrayList<>();
    }
    this.errors.add(error);
  }
}
