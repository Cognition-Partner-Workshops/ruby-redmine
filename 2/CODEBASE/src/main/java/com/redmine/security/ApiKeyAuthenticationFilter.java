package com.redmine.security;

import com.redmine.model.entity.User;
import com.redmine.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(ApiKeyAuthenticationFilter.class);

  private final UserRepository userRepository;

  @Value("${redmine.auth.api-key-header:X-Redmine-API-Key}")
  private String apiKeyHeader;

  @Value("${redmine.auth.api-key-param:key}")
  private String apiKeyParam;

  public ApiKeyAuthenticationFilter(UserRepository userRepository) {
    this.userRepository = userRepository;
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

    String apiKey = extractApiKey(request);

    if (apiKey != null && !apiKey.isBlank()) {
      Optional<User> userOpt = userRepository.findByApiKey(apiKey);

      if (userOpt.isPresent()) {
        User user = userOpt.get();
        if (user.isActive()) {
          RedmineAuthentication authentication = new RedmineAuthentication(user);
          SecurityContextHolder.getContext().setAuthentication(authentication);
          MDC.put("userId", String.valueOf(user.getId()));
          log.debug("Authenticated user {} via API key", user.getLogin());
        } else {
          log.warn("API key authentication failed: user {} is not active", user.getLogin());
        }
      } else {
        log.warn("API key authentication failed: invalid API key");
      }
    }

    filterChain.doFilter(request, response);
  }

  private String extractApiKey(HttpServletRequest request) {
    String apiKey = request.getHeader(apiKeyHeader);
    if (apiKey == null || apiKey.isBlank()) {
      apiKey = request.getParameter(apiKeyParam);
    }
    return apiKey;
  }
}
