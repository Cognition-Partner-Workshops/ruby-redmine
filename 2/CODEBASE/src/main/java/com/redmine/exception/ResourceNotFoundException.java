package com.redmine.exception;

public class ResourceNotFoundException extends RuntimeException {

  public ResourceNotFoundException(String message) {
    super(message);
  }

  public ResourceNotFoundException(String resourceType, Long id) {
    super(resourceType + " with id " + id + " not found");
  }
}
