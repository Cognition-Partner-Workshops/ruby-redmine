package com.redmine.security;

import com.redmine.model.entity.User;
import com.redmine.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class SessionTokenAuthenticationFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(SessionTokenAuthenticationFilter.class);

  private final UserRepository userRepository;
  private final AuthenticationService authenticationService;

  @Value("${redmine.auth.session-cookie-name:_redmine_session}")
  private String sessionCookieName;

  @Value("${redmine.auth.session-header:X-Redmine-Session-Token}")
  private String sessionHeader;

  public SessionTokenAuthenticationFilter(
      UserRepository userRepository, AuthenticationService authenticationService) {
    this.userRepository = userRepository;
    this.authenticationService = authenticationService;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    if (SecurityContextHolder.getContext().getAuthentication() != null
        && SecurityContextHolder.getContext().getAuthentication().isAuthenticated()) {
      filterChain.doFilter(request, response);
      return;
    }

    String sessionToken = extractSessionToken(request);

    if (sessionToken != null && !sessionToken.isBlank()) {
      Optional<User> userOpt = userRepository.findBySessionToken(sessionToken);

      if (userOpt.isPresent()) {
        User user = userOpt.get();
        AuthenticationResult result =
            authenticationService.validateUserForAuthentication(
                user, "session_token", getCorrelationId(request));

        if (result.isSuccess()) {
          RedmineAuthentication authentication = new RedmineAuthentication(user);
          SecurityContextHolder.getContext().setAuthentication(authentication);
        }
      } else {
        authenticationService.logAuthenticationFailure(
            "session_token",
            null,
            "Invalid session token",
            getCorrelationId(request),
            request.getRemoteAddr());
      }
    }

    filterChain.doFilter(request, response);
  }

  private String extractSessionToken(HttpServletRequest request) {
    String sessionToken = request.getHeader(sessionHeader);

    if (sessionToken == null || sessionToken.isBlank()) {
      Cookie[] cookies = request.getCookies();
      if (cookies != null) {
        for (Cookie cookie : cookies) {
          if (sessionCookieName.equals(cookie.getName())) {
            sessionToken = cookie.getValue();
            break;
          }
        }
      }
    }

    return sessionToken;
  }

  private String getCorrelationId(HttpServletRequest request) {
    String correlationId = request.getHeader("X-Correlation-ID");
    if (correlationId == null || correlationId.isBlank()) {
      correlationId = request.getHeader("X-Request-ID");
    }
    return correlationId;
  }
}
