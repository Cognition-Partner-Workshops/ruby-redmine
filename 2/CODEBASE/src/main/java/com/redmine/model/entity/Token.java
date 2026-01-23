package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "tokens")
public class Token {

  public static final String ACTION_API = "api";
  public static final String ACTION_SESSION = "session";
  public static final String ACTION_AUTOLOGIN = "autologin";
  public static final String ACTION_RECOVERY = "recovery";
  public static final String ACTION_REGISTER = "register";

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "user_id", nullable = false)
  private Long userId;

  @Column(nullable = false, length = 255)
  private String action;

  @Column(nullable = false, length = 128)
  private String value;

  @Column(name = "created_on", nullable = false)
  private Instant createdOn;

  @Column(name = "updated_on")
  private Instant updatedOn;

  public Token() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public Long getUserId() {
    return userId;
  }

  public void setUserId(Long userId) {
    this.userId = userId;
  }

  public String getAction() {
    return action;
  }

  public void setAction(String action) {
    this.action = action;
  }

  public String getValue() {
    return value;
  }

  public void setValue(String value) {
    this.value = value;
  }

  public Instant getCreatedOn() {
    return createdOn;
  }

  public void setCreatedOn(Instant createdOn) {
    this.createdOn = createdOn;
  }

  public Instant getUpdatedOn() {
    return updatedOn;
  }

  public void setUpdatedOn(Instant updatedOn) {
    this.updatedOn = updatedOn;
  }

  public boolean isExpired(int maxAgeDays) {
    if (updatedOn == null) {
      return false;
    }
    Instant expirationTime = updatedOn.plusSeconds(maxAgeDays * 24L * 60L * 60L);
    return Instant.now().isAfter(expirationTime);
  }
}
