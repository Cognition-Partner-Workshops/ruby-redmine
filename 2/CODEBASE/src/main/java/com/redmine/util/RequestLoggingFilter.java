package com.redmine.util;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

public class RequestLoggingFilter extends OncePerRequestFilter {

  private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

  public static final String REQUEST_METHOD_MDC_KEY = "requestMethod";
  public static final String RESPONSE_STATUS_MDC_KEY = "responseStatus";
  public static final String DURATION_MS_MDC_KEY = "durationMs";

  private final MeterRegistry meterRegistry;

  public RequestLoggingFilter(MeterRegistry meterRegistry) {
    this.meterRegistry = meterRegistry;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    if (shouldSkipLogging(request)) {
      filterChain.doFilter(request, response);
      return;
    }

    String method = request.getMethod();
    String path = request.getRequestURI();
    String queryString = request.getQueryString();

    MDC.put(REQUEST_METHOD_MDC_KEY, method);

    logIncomingRequest(method, path, queryString);

    Instant startTime = Instant.now();
    Timer.Sample timerSample = Timer.start(meterRegistry);

    try {
      filterChain.doFilter(request, response);
    } finally {
      long durationMs = Duration.between(startTime, Instant.now()).toMillis();
      int status = response.getStatus();

      MDC.put(RESPONSE_STATUS_MDC_KEY, String.valueOf(status));
      MDC.put(DURATION_MS_MDC_KEY, String.valueOf(durationMs));

      logOutgoingResponse(method, path, status, durationMs);

      recordMetrics(timerSample, method, path, status);

      MDC.remove(REQUEST_METHOD_MDC_KEY);
      MDC.remove(RESPONSE_STATUS_MDC_KEY);
      MDC.remove(DURATION_MS_MDC_KEY);
    }
  }

  private boolean shouldSkipLogging(HttpServletRequest request) {
    String path = request.getRequestURI();
    return path.startsWith("/actuator")
        || path.startsWith("/swagger")
        || path.startsWith("/api-docs")
        || path.equals("/favicon.ico");
  }

  private void logIncomingRequest(String method, String path, String queryString) {
    if (queryString != null && !queryString.isEmpty()) {
      log.info("Incoming request: {} {}?{}", method, path, queryString);
    } else {
      log.info("Incoming request: {} {}", method, path);
    }
  }

  private void logOutgoingResponse(String method, String path, int status, long durationMs) {
    if (status >= 500) {
      log.error(
          "Outgoing response: {} {} - status={} duration={}ms", method, path, status, durationMs);
    } else if (status >= 400) {
      log.warn(
          "Outgoing response: {} {} - status={} duration={}ms", method, path, status, durationMs);
    } else {
      log.info(
          "Outgoing response: {} {} - status={} duration={}ms", method, path, status, durationMs);
    }
  }

  private void recordMetrics(Timer.Sample timerSample, String method, String path, int status) {
    String normalizedPath = normalizePath(path);
    timerSample.stop(
        Timer.builder("http.request.duration")
            .description("HTTP request duration")
            .tag("method", method)
            .tag("uri", normalizedPath)
            .tag("status", String.valueOf(status))
            .register(meterRegistry));
  }

  private String normalizePath(String path) {
    return path.replaceAll("/\\d+", "/{id}").replaceAll("\\.json$", "");
  }
}
