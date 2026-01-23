package com.redmine.security;

import com.redmine.model.entity.User;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class AuthenticationService {

  private static final Logger log = LoggerFactory.getLogger(AuthenticationService.class);

  public AuthenticationResult validateUserForAuthentication(
      User user, String authMethod, String correlationId) {
    String effectiveCorrelationId = correlationId != null ? correlationId : generateCorrelationId();

    try {
      MDC.put("correlationId", effectiveCorrelationId);
      MDC.put("authMethod", authMethod);

      if (user == null) {
        logAuthenticationFailure(authMethod, null, "User not found", effectiveCorrelationId, null);
        return AuthenticationResult.failure("User not found");
      }

      MDC.put("userId", String.valueOf(user.getId()));
      MDC.put("login", user.getLogin());

      if (!user.isActive()) {
        String reason = getInactiveUserReason(user);
        logAuthenticationFailure(authMethod, user.getLogin(), reason, effectiveCorrelationId, null);
        return AuthenticationResult.failure(reason);
      }

      logAuthenticationSuccess(authMethod, user.getLogin(), effectiveCorrelationId);
      return AuthenticationResult.success(user);
    } finally {
      MDC.remove("correlationId");
      MDC.remove("authMethod");
      MDC.remove("userId");
      MDC.remove("login");
    }
  }

  public void logAuthenticationSuccess(String authMethod, String login, String correlationId) {
    String effectiveCorrelationId = correlationId != null ? correlationId : generateCorrelationId();

    log.info(
        "Authentication successful: method={}, login={}, correlationId={}",
        authMethod,
        login,
        effectiveCorrelationId);
  }

  public void logAuthenticationFailure(
      String authMethod, String login, String reason, String correlationId, String remoteAddr) {
    String effectiveCorrelationId = correlationId != null ? correlationId : generateCorrelationId();

    log.warn(
        "Authentication failed: method={}, login={}, reason={}, correlationId={}, remoteAddr={}",
        authMethod,
        login != null ? login : "unknown",
        reason,
        effectiveCorrelationId,
        remoteAddr != null ? remoteAddr : "unknown");
  }

  private String getInactiveUserReason(User user) {
    int status = user.getStatus();
    return switch (status) {
      case User.STATUS_LOCKED -> "User account is locked";
      case User.STATUS_REGISTERED -> "User account is not yet activated";
      case User.STATUS_ANONYMOUS -> "Anonymous user cannot authenticate";
      default -> "User account is not active (status=" + status + ")";
    };
  }

  private String generateCorrelationId() {
    return UUID.randomUUID().toString();
  }

  public AuthenticationResult authenticateWithPassword(
      User user, String password, String correlationId, String remoteAddr) {
    String effectiveCorrelationId = correlationId != null ? correlationId : generateCorrelationId();

    try {
      MDC.put("correlationId", effectiveCorrelationId);
      MDC.put("authMethod", "password");

      if (user == null) {
        logAuthenticationFailure(
            "password", null, "User not found", effectiveCorrelationId, remoteAddr);
        return AuthenticationResult.failure("Invalid credentials");
      }

      MDC.put("userId", String.valueOf(user.getId()));
      MDC.put("login", user.getLogin());

      if (!user.isActive()) {
        String reason = getInactiveUserReason(user);
        logAuthenticationFailure(
            "password", user.getLogin(), reason, effectiveCorrelationId, remoteAddr);
        return AuthenticationResult.failure(reason);
      }

      if (!user.checkPassword(password)) {
        logAuthenticationFailure(
            "password", user.getLogin(), "Invalid password", effectiveCorrelationId, remoteAddr);
        return AuthenticationResult.failure("Invalid credentials");
      }

      logAuthenticationSuccess("password", user.getLogin(), effectiveCorrelationId);
      return AuthenticationResult.success(user);
    } finally {
      MDC.remove("correlationId");
      MDC.remove("authMethod");
      MDC.remove("userId");
      MDC.remove("login");
    }
  }

  public AuthenticationResult authenticateWithApiKey(
      User user, String correlationId, String remoteAddr) {
    String effectiveCorrelationId = correlationId != null ? correlationId : generateCorrelationId();

    try {
      MDC.put("correlationId", effectiveCorrelationId);
      MDC.put("authMethod", "api_key");

      if (user == null) {
        logAuthenticationFailure(
            "api_key", null, "Invalid API key", effectiveCorrelationId, remoteAddr);
        return AuthenticationResult.failure("Invalid API key");
      }

      MDC.put("userId", String.valueOf(user.getId()));
      MDC.put("login", user.getLogin());

      if (!user.isActive()) {
        String reason = getInactiveUserReason(user);
        logAuthenticationFailure(
            "api_key", user.getLogin(), reason, effectiveCorrelationId, remoteAddr);
        return AuthenticationResult.failure(reason);
      }

      logAuthenticationSuccess("api_key", user.getLogin(), effectiveCorrelationId);
      return AuthenticationResult.success(user);
    } finally {
      MDC.remove("correlationId");
      MDC.remove("authMethod");
      MDC.remove("userId");
      MDC.remove("login");
    }
  }

  public AuthenticationResult authenticateWithSessionToken(
      User user, String correlationId, String remoteAddr) {
    String effectiveCorrelationId = correlationId != null ? correlationId : generateCorrelationId();

    try {
      MDC.put("correlationId", effectiveCorrelationId);
      MDC.put("authMethod", "session_token");

      if (user == null) {
        logAuthenticationFailure(
            "session_token", null, "Invalid session token", effectiveCorrelationId, remoteAddr);
        return AuthenticationResult.failure("Invalid session token");
      }

      MDC.put("userId", String.valueOf(user.getId()));
      MDC.put("login", user.getLogin());

      if (!user.isActive()) {
        String reason = getInactiveUserReason(user);
        logAuthenticationFailure(
            "session_token", user.getLogin(), reason, effectiveCorrelationId, remoteAddr);
        return AuthenticationResult.failure(reason);
      }

      logAuthenticationSuccess("session_token", user.getLogin(), effectiveCorrelationId);
      return AuthenticationResult.success(user);
    } finally {
      MDC.remove("correlationId");
      MDC.remove("authMethod");
      MDC.remove("userId");
      MDC.remove("login");
    }
  }
}
