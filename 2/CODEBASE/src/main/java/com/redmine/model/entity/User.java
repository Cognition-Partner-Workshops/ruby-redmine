package com.redmine.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "users")
public class User {

  public static final int STATUS_ANONYMOUS = 0;
  public static final int STATUS_ACTIVE = 1;
  public static final int STATUS_REGISTERED = 2;
  public static final int STATUS_LOCKED = 3;

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 60)
  private String login;

  @Column(name = "hashed_password", length = 40)
  private String hashedPassword;

  @Column(name = "salt", length = 64)
  private String salt;

  @Column(name = "firstname", length = 30)
  private String firstname;

  @Column(name = "lastname", length = 255)
  private String lastname;

  @Column(name = "admin", nullable = false)
  private boolean admin = false;

  @Column(name = "status", nullable = false)
  private int status = STATUS_ACTIVE;

  @Column(name = "last_login_on")
  private Instant lastLoginOn;

  @Column(name = "language", length = 5)
  private String language;

  @Column(name = "auth_source_id")
  private Long authSourceId;

  @Column(name = "created_on")
  private Instant createdOn;

  @Column(name = "updated_on")
  private Instant updatedOn;

  @Column(name = "type", length = 255)
  private String type;

  @Column(name = "mail_notification", length = 255)
  private String mailNotification;

  @Column(name = "passwd_changed_on")
  private Instant passwdChangedOn;

  @Column(name = "twofa_scheme", length = 255)
  private String twofaScheme;

  public User() {}

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }

  public String getLogin() {
    return login;
  }

  public void setLogin(String login) {
    this.login = login;
  }

  public String getHashedPassword() {
    return hashedPassword;
  }

  public void setHashedPassword(String hashedPassword) {
    this.hashedPassword = hashedPassword;
  }

  public String getSalt() {
    return salt;
  }

  public void setSalt(String salt) {
    this.salt = salt;
  }

  public String getFirstname() {
    return firstname;
  }

  public void setFirstname(String firstname) {
    this.firstname = firstname;
  }

  public String getLastname() {
    return lastname;
  }

  public void setLastname(String lastname) {
    this.lastname = lastname;
  }

  public boolean isAdmin() {
    return admin;
  }

  public void setAdmin(boolean admin) {
    this.admin = admin;
  }

  public int getStatus() {
    return status;
  }

  public void setStatus(int status) {
    this.status = status;
  }

  public boolean isActive() {
    return status == STATUS_ACTIVE;
  }

  public Instant getLastLoginOn() {
    return lastLoginOn;
  }

  public void setLastLoginOn(Instant lastLoginOn) {
    this.lastLoginOn = lastLoginOn;
  }

  public String getLanguage() {
    return language;
  }

  public void setLanguage(String language) {
    this.language = language;
  }

  public Long getAuthSourceId() {
    return authSourceId;
  }

  public void setAuthSourceId(Long authSourceId) {
    this.authSourceId = authSourceId;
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

  public String getType() {
    return type;
  }

  public void setType(String type) {
    this.type = type;
  }

  public String getMailNotification() {
    return mailNotification;
  }

  public void setMailNotification(String mailNotification) {
    this.mailNotification = mailNotification;
  }

  public Instant getPasswdChangedOn() {
    return passwdChangedOn;
  }

  public void setPasswdChangedOn(Instant passwdChangedOn) {
    this.passwdChangedOn = passwdChangedOn;
  }

  public String getTwofaScheme() {
    return twofaScheme;
  }

  public void setTwofaScheme(String twofaScheme) {
    this.twofaScheme = twofaScheme;
  }

  public String getFullName() {
    if (firstname != null && lastname != null) {
      return firstname + " " + lastname;
    } else if (firstname != null) {
      return firstname;
    } else if (lastname != null) {
      return lastname;
    }
    return login;
  }

  public boolean checkPassword(String clearPassword) {
    if (hashedPassword == null || salt == null) {
      return false;
    }
    String hashed = hashPassword(clearPassword, salt);
    return hashedPassword.equals(hashed);
  }

  private String hashPassword(String clearPassword, String salt) {
    return sha1(salt + sha1(clearPassword));
  }

  private String sha1(String input) {
    try {
      java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-1");
      byte[] digest = md.digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
      StringBuilder sb = new StringBuilder();
      for (byte b : digest) {
        sb.append(String.format("%02x", b));
      }
      return sb.toString();
    } catch (java.security.NoSuchAlgorithmException e) {
      throw new RuntimeException("SHA-1 algorithm not available", e);
    }
  }
}
