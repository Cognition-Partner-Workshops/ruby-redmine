package com.redmine.security;

import com.redmine.model.entity.User;
import com.redmine.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

  private final UserRepository userRepository;
  private final AuthenticationService authenticationService;

  @Value("${redmine.auth.api-key-header:X-Redmine-API-Key}")
  private String apiKeyHeader;

  @Value("${redmine.auth.api-key-param:key}")
  private String apiKeyParam;

  public ApiKeyAuthenticationFilter(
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

    String apiKey = extractApiKey(request);

    if (apiKey != null && !apiKey.isBlank()) {
      Optional<User> userOpt = userRepository.findByApiKey(apiKey);

      if (userOpt.isPresent()) {
        User user = userOpt.get();
        AuthenticationResult result =
            authenticationService.authenticateWithApiKey(
                user, getCorrelationId(request), request.getRemoteAddr());

        if (result.isSuccess()) {
          RedmineAuthentication authentication = new RedmineAuthentication(user);
          SecurityContextHolder.getContext().setAuthentication(authentication);
        }
      } else {
        authenticationService.logAuthenticationFailure(
            "api_key", null, "Invalid API key", getCorrelationId(request), request.getRemoteAddr());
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

  private String getCorrelationId(HttpServletRequest request) {
    String correlationId = request.getHeader("X-Correlation-ID");
    if (correlationId == null || correlationId.isBlank()) {
      correlationId = request.getHeader("X-Request-ID");
    }
    return correlationId;
  }
}
