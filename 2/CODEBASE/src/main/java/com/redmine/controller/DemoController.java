package com.redmine.controller;

import io.micrometer.core.annotation.Timed;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/demo")
public class DemoController {

  private static final Logger log = LoggerFactory.getLogger(DemoController.class);

  @Value("${spring.application.name}")
  private String applicationName;

  @GetMapping("/health")
  @Timed(value = "demo.health", description = "Demo health check endpoint")
  public ResponseEntity<Map<String, Object>> health() {
    log.info("Demo health check requested");

    Map<String, Object> response = new HashMap<>();
    response.put("status", "UP");
    response.put("application", applicationName);
    response.put("timestamp", Instant.now().toString());
    response.put("correlationId", MDC.get("correlationId"));
    response.put("java_version", System.getProperty("java.version"));
    response.put("spring_boot_version", "3.3.6");

    return ResponseEntity.ok(response);
  }

  @GetMapping("/error-model")
  @Timed(value = "demo.error_model", description = "Demo error model endpoint")
  public ResponseEntity<Map<String, Object>> errorModel() {
    log.info("Demo error model requested");

    Map<String, Object> response = new HashMap<>();
    response.put("description", "Standard Redmine-compatible error response format");
    response.put(
        "success_response",
        Map.of(
            "time_entry",
            Map.of("id", 123, "project", Map.of("id", 1, "name", "Project Name"), "hours", 2.5)));
    response.put(
        "list_response",
        Map.of(
            "time_entries", "[]",
            "total_count", 100,
            "offset", 0,
            "limit", 25));
    response.put(
        "error_response",
        Map.of("errors", new String[] {"Hours cannot be blank", "Activity is invalid"}));

    return ResponseEntity.ok(response);
  }

  @GetMapping("/routing")
  @Timed(value = "demo.routing", description = "Demo routing endpoint")
  public ResponseEntity<Map<String, Object>> routing() {
    log.info("Demo routing endpoint requested");

    Map<String, Object> response = new HashMap<>();
    response.put("service", "spring-boot");
    response.put("version", "0.0.1-SNAPSHOT");
    response.put("timestamp", Instant.now().toString());
    response.put("correlationId", MDC.get("correlationId"));
    response.put(
        "routing_info",
        Map.of(
            "pattern", "strangler-fig",
            "description", "Traffic routed from Rails to Spring Boot via API Gateway",
            "endpoints_migrated", new String[] {"/time_entries"}));

    return ResponseEntity.ok(response);
  }
}
