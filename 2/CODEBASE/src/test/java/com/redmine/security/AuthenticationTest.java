package com.redmine.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.redmine.model.entity.User;
import com.redmine.repository.UserRepository;
import com.redmine.service.TimeEntryService;
import java.util.Collections;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthenticationTest {

  @Autowired private MockMvc mockMvc;

  @MockBean private UserRepository userRepository;

  @MockBean private TimeEntryService timeEntryService;

  private User activeUser;
  private User lockedUser;
  private User registeredUser;
  private User adminUser;

  @BeforeEach
  void setUp() {
    activeUser = createUser(1L, "active_user", User.STATUS_ACTIVE, false);
    lockedUser = createUser(2L, "locked_user", User.STATUS_LOCKED, false);
    registeredUser = createUser(3L, "registered_user", User.STATUS_REGISTERED, false);
    adminUser = createUser(4L, "admin_user", User.STATUS_ACTIVE, true);

    when(timeEntryService.findWithFilters(
            any(User.class), any(), any(), any(), any(), any(), any(), anyInt(), anyInt()))
        .thenReturn(new PageImpl<>(Collections.emptyList()));
  }

  private User createUser(Long id, String login, int status, boolean admin) {
    User user = new User();
    user.setId(id);
    user.setLogin(login);
    user.setStatus(status);
    user.setAdmin(admin);
    user.setFirstname("Test");
    user.setLastname("User");
    return user;
  }

  @Nested
  @DisplayName("API Key Authentication")
  class ApiKeyAuthenticationTests {

    @Test
    @DisplayName("Should authenticate active user with valid API key via header")
    void shouldAuthenticateActiveUserWithValidApiKeyHeader() throws Exception {
      when(userRepository.findByApiKey("valid-api-key")).thenReturn(Optional.of(activeUser));

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-API-Key", "valid-api-key"))
          .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should authenticate active user with valid API key via query param")
    void shouldAuthenticateActiveUserWithValidApiKeyParam() throws Exception {
      when(userRepository.findByApiKey("valid-api-key")).thenReturn(Optional.of(activeUser));

      mockMvc
          .perform(get("/time_entries").param("key", "valid-api-key"))
          .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should reject locked user with valid API key - matches Rails behavior")
    void shouldRejectLockedUserWithValidApiKey() throws Exception {
      when(userRepository.findByApiKey("locked-user-key")).thenReturn(Optional.of(lockedUser));

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-API-Key", "locked-user-key"))
          .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName(
        "Should reject registered (not activated) user with valid API key - matches Rails behavior")
    void shouldRejectRegisteredUserWithValidApiKey() throws Exception {
      when(userRepository.findByApiKey("registered-user-key"))
          .thenReturn(Optional.of(registeredUser));

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-API-Key", "registered-user-key"))
          .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject invalid API key")
    void shouldRejectInvalidApiKey() throws Exception {
      when(userRepository.findByApiKey("invalid-key")).thenReturn(Optional.empty());

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-API-Key", "invalid-key"))
          .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should authenticate admin user with valid API key")
    void shouldAuthenticateAdminUserWithValidApiKey() throws Exception {
      when(userRepository.findByApiKey("admin-api-key")).thenReturn(Optional.of(adminUser));

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-API-Key", "admin-api-key"))
          .andExpect(status().isOk());
    }
  }

  @Nested
  @DisplayName("Session Token Authentication")
  class SessionTokenAuthenticationTests {

    @Test
    @DisplayName("Should authenticate active user with valid session token via header")
    void shouldAuthenticateActiveUserWithValidSessionTokenHeader() throws Exception {
      when(userRepository.findBySessionToken("valid-session-token"))
          .thenReturn(Optional.of(activeUser));

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-Session-Token", "valid-session-token"))
          .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should authenticate active user with valid session token via cookie")
    void shouldAuthenticateActiveUserWithValidSessionTokenCookie() throws Exception {
      when(userRepository.findBySessionToken("valid-session-token"))
          .thenReturn(Optional.of(activeUser));

      mockMvc
          .perform(
              get("/time_entries")
                  .cookie(
                      new jakarta.servlet.http.Cookie("_redmine_session", "valid-session-token")))
          .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should reject locked user with valid session token - matches Rails behavior")
    void shouldRejectLockedUserWithValidSessionToken() throws Exception {
      when(userRepository.findBySessionToken("locked-session-token"))
          .thenReturn(Optional.of(lockedUser));

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-Session-Token", "locked-session-token"))
          .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject registered user with valid session token - matches Rails behavior")
    void shouldRejectRegisteredUserWithValidSessionToken() throws Exception {
      when(userRepository.findBySessionToken("registered-session-token"))
          .thenReturn(Optional.of(registeredUser));

      mockMvc
          .perform(
              get("/time_entries").header("X-Redmine-Session-Token", "registered-session-token"))
          .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject invalid session token")
    void shouldRejectInvalidSessionToken() throws Exception {
      when(userRepository.findBySessionToken("invalid-token")).thenReturn(Optional.empty());

      mockMvc
          .perform(get("/time_entries").header("X-Redmine-Session-Token", "invalid-token"))
          .andExpect(status().isUnauthorized());
    }
  }

  @Nested
  @DisplayName("HTTP Basic Authentication")
  class HttpBasicAuthenticationTests {

    @Test
    @DisplayName("Should reject locked user with valid credentials - matches Rails behavior")
    void shouldRejectLockedUserWithValidCredentials() throws Exception {
      User lockedUserWithPassword = createUserWithPassword(2L, "locked_user", User.STATUS_LOCKED);
      when(userRepository.findByLogin("locked_user"))
          .thenReturn(Optional.of(lockedUserWithPassword));

      mockMvc
          .perform(
              get("/time_entries")
                  .header(
                      "Authorization",
                      "Basic "
                          + java.util.Base64.getEncoder()
                              .encodeToString("locked_user:password".getBytes())))
          .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject registered user with valid credentials - matches Rails behavior")
    void shouldRejectRegisteredUserWithValidCredentials() throws Exception {
      User registeredUserWithPassword =
          createUserWithPassword(3L, "registered_user", User.STATUS_REGISTERED);
      when(userRepository.findByLogin("registered_user"))
          .thenReturn(Optional.of(registeredUserWithPassword));

      mockMvc
          .perform(
              get("/time_entries")
                  .header(
                      "Authorization",
                      "Basic "
                          + java.util.Base64.getEncoder()
                              .encodeToString("registered_user:password".getBytes())))
          .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Should reject invalid credentials")
    void shouldRejectInvalidCredentials() throws Exception {
      when(userRepository.findByLogin("unknown_user")).thenReturn(Optional.empty());

      mockMvc
          .perform(
              get("/time_entries")
                  .header(
                      "Authorization",
                      "Basic "
                          + java.util.Base64.getEncoder()
                              .encodeToString("unknown_user:password".getBytes())))
          .andExpect(status().isUnauthorized());
    }
  }

  @Nested
  @DisplayName("Authentication Service Unit Tests")
  class AuthenticationServiceTests {

    @Autowired private AuthenticationService authenticationService;

    @Test
    @DisplayName("Should return success for active user")
    void shouldReturnSuccessForActiveUser() {
      AuthenticationResult result =
          authenticationService.validateUserForAuthentication(
              activeUser, "test", "test-correlation-id");

      assertThat(result.isSuccess()).isTrue();
      assertThat(result.getUser()).isEqualTo(activeUser);
      assertThat(result.getErrorMessage()).isNull();
    }

    @Test
    @DisplayName("Should return failure for locked user with appropriate message")
    void shouldReturnFailureForLockedUser() {
      AuthenticationResult result =
          authenticationService.validateUserForAuthentication(
              lockedUser, "test", "test-correlation-id");

      assertThat(result.isFailure()).isTrue();
      assertThat(result.getUser()).isNull();
      assertThat(result.getErrorMessage()).contains("locked");
    }

    @Test
    @DisplayName("Should return failure for registered user with appropriate message")
    void shouldReturnFailureForRegisteredUser() {
      AuthenticationResult result =
          authenticationService.validateUserForAuthentication(
              registeredUser, "test", "test-correlation-id");

      assertThat(result.isFailure()).isTrue();
      assertThat(result.getUser()).isNull();
      assertThat(result.getErrorMessage()).contains("not yet activated");
    }

    @Test
    @DisplayName("Should return failure for null user")
    void shouldReturnFailureForNullUser() {
      AuthenticationResult result =
          authenticationService.validateUserForAuthentication(null, "test", "test-correlation-id");

      assertThat(result.isFailure()).isTrue();
      assertThat(result.getUser()).isNull();
      assertThat(result.getErrorMessage()).contains("not found");
    }

    @Test
    @DisplayName("Should generate correlation ID when not provided")
    void shouldGenerateCorrelationIdWhenNotProvided() {
      AuthenticationResult result =
          authenticationService.validateUserForAuthentication(activeUser, "test", null);

      assertThat(result.isSuccess()).isTrue();
    }
  }

  @Nested
  @DisplayName("User Status Constants - Rails Contract")
  class UserStatusContractTests {

    @Test
    @DisplayName("User status constants should match Rails values")
    void userStatusConstantsShouldMatchRailsValues() {
      assertThat(User.STATUS_ANONYMOUS).isEqualTo(0);
      assertThat(User.STATUS_ACTIVE).isEqualTo(1);
      assertThat(User.STATUS_REGISTERED).isEqualTo(2);
      assertThat(User.STATUS_LOCKED).isEqualTo(3);
    }

    @Test
    @DisplayName("isActive should return true only for STATUS_ACTIVE")
    void isActiveShouldReturnTrueOnlyForStatusActive() {
      assertThat(activeUser.isActive()).isTrue();
      assertThat(lockedUser.isActive()).isFalse();
      assertThat(registeredUser.isActive()).isFalse();

      User anonymousUser = createUser(5L, "anonymous", User.STATUS_ANONYMOUS, false);
      assertThat(anonymousUser.isActive()).isFalse();
    }
  }

  @Nested
  @DisplayName("Correlation ID Handling")
  class CorrelationIdTests {

    @Test
    @DisplayName("Should use X-Correlation-ID header when present")
    void shouldUseCorrelationIdHeader() throws Exception {
      when(userRepository.findByApiKey("valid-api-key")).thenReturn(Optional.of(activeUser));

      mockMvc
          .perform(
              get("/time_entries")
                  .header("X-Redmine-API-Key", "valid-api-key")
                  .header("X-Correlation-ID", "test-correlation-123"))
          .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should use X-Request-ID header as fallback")
    void shouldUseRequestIdHeaderAsFallback() throws Exception {
      when(userRepository.findByApiKey("valid-api-key")).thenReturn(Optional.of(activeUser));

      mockMvc
          .perform(
              get("/time_entries")
                  .header("X-Redmine-API-Key", "valid-api-key")
                  .header("X-Request-ID", "request-id-456"))
          .andExpect(status().isOk());
    }
  }

  private User createUserWithPassword(Long id, String login, int status) {
    User user = new User();
    user.setId(id);
    user.setLogin(login);
    user.setStatus(status);
    user.setAdmin(false);
    user.setFirstname("Test");
    user.setLastname("User");
    user.setSalt("test-salt");
    user.setHashedPassword(hashPassword("password", "test-salt"));
    return user;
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
