package com.redmine.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.redmine.event.TimeEntryEvent;
import com.redmine.model.entity.Webhook;
import com.redmine.repository.WebhookRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class WebhookService {

  private static final Logger log = LoggerFactory.getLogger(WebhookService.class);
  private static final int MAX_RETRY_ATTEMPTS = 3;
  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

  private final WebhookRepository webhookRepository;
  private final ObjectMapper objectMapper;
  private HttpClient httpClient;

  @Value("${redmine.webhook.enabled:true}")
  private boolean webhooksEnabled;

  @Value("${redmine.webhook.retry-delay-ms:1000}")
  private long retryDelayMs;

  public WebhookService(WebhookRepository webhookRepository, ObjectMapper objectMapper) {
    this.webhookRepository = webhookRepository;
    this.objectMapper = objectMapper;
    this.httpClient =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
  }

  void setHttpClient(HttpClient httpClient) {
    this.httpClient = httpClient;
  }

  @Async
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void handleTimeEntryEvent(TimeEntryEvent event) {
    if (!webhooksEnabled) {
      log.debug(
          "Webhooks disabled, skipping event {} [correlationId={}]",
          event.getEventName(),
          event.getCorrelationId());
      return;
    }

    log.info(
        "Processing webhook event {} for time entry {} [correlationId={}]",
        event.getEventName(),
        event.getTimeEntry().getId(),
        event.getCorrelationId());

    List<Webhook> webhooks = findWebhooksForProject(event.getProjectId());

    if (webhooks.isEmpty()) {
      log.debug(
          "No webhooks configured for project {} [correlationId={}]",
          event.getProjectId(),
          event.getCorrelationId());
      return;
    }

    String payload = buildPayload(event);
    if (payload == null) {
      log.error(
          "Failed to build payload for event {} [correlationId={}]",
          event.getEventName(),
          event.getCorrelationId());
      return;
    }

    for (Webhook webhook : webhooks) {
      deliverWebhookAsync(webhook, event, payload);
    }
  }

  private List<Webhook> findWebhooksForProject(Long projectId) {
    if (projectId == null) {
      return webhookRepository.findEnabledGlobalWebhooks();
    }
    return webhookRepository.findEnabledWebhooksForProject(projectId);
  }

  private String buildPayload(TimeEntryEvent event) {
    try {
      Map<String, Object> payload = new HashMap<>();
      payload.put("event", event.getEventName());
      payload.put("time_entry", event.getTimeEntry());
      payload.put("correlation_id", event.getCorrelationId());
      return objectMapper.writeValueAsString(payload);
    } catch (JsonProcessingException e) {
      log.error("Failed to serialize webhook payload", e);
      return null;
    }
  }

  private void deliverWebhookAsync(Webhook webhook, TimeEntryEvent event, String payload) {
    CompletableFuture.runAsync(() -> deliverWithRetry(webhook, event, payload, 1));
  }

  private void deliverWithRetry(
      Webhook webhook, TimeEntryEvent event, String payload, int attempt) {
    String correlationId = event.getCorrelationId();
    String webhookUrl = webhook.getEffectiveUrl();

    log.info(
        "Delivering webhook to {} (attempt {}/{}) [correlationId={}, webhookId={}]",
        webhookUrl,
        attempt,
        MAX_RETRY_ATTEMPTS,
        correlationId,
        webhook.getId());

    try {
      HttpRequest request =
          HttpRequest.newBuilder()
              .uri(URI.create(webhookUrl))
              .timeout(REQUEST_TIMEOUT)
              .header("Content-Type", "application/json")
              .header("X-Redmine-Event", event.getEventName())
              .header("X-Correlation-Id", correlationId)
              .POST(HttpRequest.BodyPublishers.ofString(payload))
              .build();

      HttpResponse<String> response =
          httpClient.send(request, HttpResponse.BodyHandlers.ofString());

      if (response.statusCode() >= 200 && response.statusCode() < 300) {
        log.info(
            "Webhook delivered successfully to {} (status={}) [correlationId={}, webhookId={}]",
            webhookUrl,
            response.statusCode(),
            correlationId,
            webhook.getId());
      } else {
        log.warn(
            "Webhook delivery failed to {} (status={}) [correlationId={}, webhookId={}]",
            webhookUrl,
            response.statusCode(),
            correlationId,
            webhook.getId());
        retryIfPossible(webhook, event, payload, attempt);
      }
    } catch (Exception e) {
      log.error(
          "Webhook delivery error to {} (attempt {}/{}) [correlationId={}, webhookId={}]: {}",
          webhookUrl,
          attempt,
          MAX_RETRY_ATTEMPTS,
          correlationId,
          webhook.getId(),
          e.getMessage());
      retryIfPossible(webhook, event, payload, attempt);
    }
  }

  private void retryIfPossible(
      Webhook webhook, TimeEntryEvent event, String payload, int currentAttempt) {
    if (currentAttempt < MAX_RETRY_ATTEMPTS) {
      try {
        long delay = retryDelayMs * (long) Math.pow(2, currentAttempt - 1);
        log.debug(
            "Scheduling retry in {}ms for webhook {} [correlationId={}]",
            delay,
            webhook.getId(),
            event.getCorrelationId());
        Thread.sleep(delay);
        deliverWithRetry(webhook, event, payload, currentAttempt + 1);
      } catch (InterruptedException ie) {
        Thread.currentThread().interrupt();
        log.warn(
            "Webhook retry interrupted for webhook {} [correlationId={}]",
            webhook.getId(),
            event.getCorrelationId());
      }
    } else {
      log.error(
          "Webhook delivery failed after {} attempts to {} [correlationId={}, webhookId={}]",
          MAX_RETRY_ATTEMPTS,
          webhook.getEffectiveUrl(),
          event.getCorrelationId(),
          webhook.getId());
    }
  }

  public void setWebhooksEnabled(boolean enabled) {
    this.webhooksEnabled = enabled;
  }

  public void setRetryDelayMs(long retryDelayMs) {
    this.retryDelayMs = retryDelayMs;
  }
}
