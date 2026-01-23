package com.redmine.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redmine.event.TimeEntryEvent;
import com.redmine.model.dto.TimeEntryDto;
import com.redmine.model.entity.Webhook;
import com.redmine.repository.WebhookRepository;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WebhookServiceTest {

  @Mock private WebhookRepository webhookRepository;

  @Mock private HttpClient httpClient;

  private ObjectMapper objectMapper;
  private WebhookService webhookService;

  @BeforeEach
  void setUp() {
    objectMapper = new ObjectMapper();
    objectMapper.findAndRegisterModules();
    webhookService = new WebhookService(webhookRepository, objectMapper);
    webhookService.setHttpClient(httpClient);
    webhookService.setWebhooksEnabled(true);
    webhookService.setRetryDelayMs(10);
  }

  @Test
  void handleTimeEntryEvent_whenWebhooksDisabled_doesNothing() {
    webhookService.setWebhooksEnabled(false);

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.CREATED);

    webhookService.handleTimeEntryEvent(event);

    verify(webhookRepository, never()).findEnabledWebhooksForProject(any());
    verify(webhookRepository, never()).findEnabledGlobalWebhooks();
  }

  @Test
  void handleTimeEntryEvent_whenNoWebhooksConfigured_doesNothing() throws Exception {
    when(webhookRepository.findEnabledWebhooksForProject(1L)).thenReturn(Collections.emptyList());

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.CREATED);

    webhookService.handleTimeEntryEvent(event);

    verify(webhookRepository).findEnabledWebhooksForProject(1L);
    verify(httpClient, never()).send(any(), any());
  }

  @Test
  void handleTimeEntryEvent_whenProjectIdNull_usesGlobalWebhooks() throws Exception {
    when(webhookRepository.findEnabledGlobalWebhooks()).thenReturn(Collections.emptyList());

    TimeEntryDto dto = createTestTimeEntryDto();
    TimeEntryEvent event =
        new TimeEntryEvent(TimeEntryEvent.EventType.CREATED, dto, null, "test-correlation-id");

    webhookService.handleTimeEntryEvent(event);

    verify(webhookRepository).findEnabledGlobalWebhooks();
    verify(webhookRepository, never()).findEnabledWebhooksForProject(any());
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleTimeEntryEvent_deliversWebhookSuccessfully() throws Exception {
    Webhook webhook = createTestWebhook(1L, "https://example.com/webhook");
    when(webhookRepository.findEnabledWebhooksForProject(1L)).thenReturn(List.of(webhook));

    HttpResponse<String> mockResponse = mock(HttpResponse.class);
    when(mockResponse.statusCode()).thenReturn(200);

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.CREATED);

    CountDownLatch latch = new CountDownLatch(1);
    when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
        .thenAnswer(
            invocation -> {
              latch.countDown();
              return mockResponse;
            });

    webhookService.handleTimeEntryEvent(event);

    assertTrue(latch.await(5, TimeUnit.SECONDS), "Webhook should be delivered");
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleTimeEntryEvent_retriesOnFailure() throws Exception {
    Webhook webhook = createTestWebhook(1L, "https://example.com/webhook");
    when(webhookRepository.findEnabledWebhooksForProject(1L)).thenReturn(List.of(webhook));

    HttpResponse<String> failResponse = mock(HttpResponse.class);
    when(failResponse.statusCode()).thenReturn(500);

    HttpResponse<String> successResponse = mock(HttpResponse.class);
    when(successResponse.statusCode()).thenReturn(200);

    AtomicInteger callCount = new AtomicInteger(0);
    CountDownLatch latch = new CountDownLatch(3);

    when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
        .thenAnswer(
            invocation -> {
              int count = callCount.incrementAndGet();
              latch.countDown();
              if (count < 3) {
                return failResponse;
              }
              return successResponse;
            });

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.CREATED);

    webhookService.handleTimeEntryEvent(event);

    assertTrue(latch.await(10, TimeUnit.SECONDS), "Should retry 3 times");
    assertEquals(3, callCount.get(), "Should have made 3 attempts");
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleTimeEntryEvent_stopsAfterMaxRetries() throws Exception {
    Webhook webhook = createTestWebhook(1L, "https://example.com/webhook");
    when(webhookRepository.findEnabledWebhooksForProject(1L)).thenReturn(List.of(webhook));

    HttpResponse<String> failResponse = mock(HttpResponse.class);
    when(failResponse.statusCode()).thenReturn(500);

    AtomicInteger callCount = new AtomicInteger(0);
    CountDownLatch latch = new CountDownLatch(3);

    when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
        .thenAnswer(
            invocation -> {
              callCount.incrementAndGet();
              latch.countDown();
              return failResponse;
            });

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.CREATED);

    webhookService.handleTimeEntryEvent(event);

    assertTrue(latch.await(10, TimeUnit.SECONDS), "Should complete 3 attempts");
    Thread.sleep(100);
    assertEquals(3, callCount.get(), "Should stop after 3 attempts");
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleTimeEntryEvent_sendsCorrectHeaders() throws Exception {
    Webhook webhook = createTestWebhook(1L, "https://example.com/webhook");
    when(webhookRepository.findEnabledWebhooksForProject(1L)).thenReturn(List.of(webhook));

    HttpResponse<String> mockResponse = mock(HttpResponse.class);
    when(mockResponse.statusCode()).thenReturn(200);

    ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
    CountDownLatch latch = new CountDownLatch(1);

    when(httpClient.send(requestCaptor.capture(), any(HttpResponse.BodyHandler.class)))
        .thenAnswer(
            invocation -> {
              latch.countDown();
              return mockResponse;
            });

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.UPDATED);

    webhookService.handleTimeEntryEvent(event);

    assertTrue(latch.await(5, TimeUnit.SECONDS), "Webhook should be delivered");

    HttpRequest capturedRequest = requestCaptor.getValue();
    assertEquals("https://example.com/webhook", capturedRequest.uri().toString());
    assertTrue(
        capturedRequest
            .headers()
            .firstValue("Content-Type")
            .orElse("")
            .contains("application/json"));
    assertEquals(
        "time_entry.updated", capturedRequest.headers().firstValue("X-Redmine-Event").orElse(""));
    assertTrue(capturedRequest.headers().firstValue("X-Correlation-Id").isPresent());
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleTimeEntryEvent_usesPayloadUrlWhenSet() throws Exception {
    Webhook webhook = new Webhook();
    webhook.setId(1L);
    webhook.setUrl("https://example.com/default");
    webhook.setPayloadUrl("https://example.com/payload");
    webhook.setEnabled(true);
    webhook.setAllProjects(false);

    when(webhookRepository.findEnabledWebhooksForProject(1L)).thenReturn(List.of(webhook));

    HttpResponse<String> mockResponse = mock(HttpResponse.class);
    when(mockResponse.statusCode()).thenReturn(200);

    ArgumentCaptor<HttpRequest> requestCaptor = ArgumentCaptor.forClass(HttpRequest.class);
    CountDownLatch latch = new CountDownLatch(1);

    when(httpClient.send(requestCaptor.capture(), any(HttpResponse.BodyHandler.class)))
        .thenAnswer(
            invocation -> {
              latch.countDown();
              return mockResponse;
            });

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.DELETED);

    webhookService.handleTimeEntryEvent(event);

    assertTrue(latch.await(5, TimeUnit.SECONDS), "Webhook should be delivered");

    HttpRequest capturedRequest = requestCaptor.getValue();
    assertEquals("https://example.com/payload", capturedRequest.uri().toString());
  }

  @Test
  @SuppressWarnings("unchecked")
  void handleTimeEntryEvent_deliversToMultipleWebhooks() throws Exception {
    Webhook webhook1 = createTestWebhook(1L, "https://example.com/webhook1");
    Webhook webhook2 = createTestWebhook(2L, "https://example.com/webhook2");
    when(webhookRepository.findEnabledWebhooksForProject(1L))
        .thenReturn(List.of(webhook1, webhook2));

    HttpResponse<String> mockResponse = mock(HttpResponse.class);
    when(mockResponse.statusCode()).thenReturn(200);

    AtomicInteger callCount = new AtomicInteger(0);
    CountDownLatch latch = new CountDownLatch(2);

    when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
        .thenAnswer(
            invocation -> {
              callCount.incrementAndGet();
              latch.countDown();
              return mockResponse;
            });

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.CREATED);

    webhookService.handleTimeEntryEvent(event);

    assertTrue(latch.await(5, TimeUnit.SECONDS), "Both webhooks should be delivered");
    assertEquals(2, callCount.get(), "Should deliver to both webhooks");
  }

  @Test
  void handleTimeEntryEvent_handlesExceptionDuringDelivery() throws Exception {
    Webhook webhook = createTestWebhook(1L, "https://example.com/webhook");
    when(webhookRepository.findEnabledWebhooksForProject(1L)).thenReturn(List.of(webhook));

    AtomicInteger callCount = new AtomicInteger(0);
    CountDownLatch latch = new CountDownLatch(3);

    when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
        .thenAnswer(
            invocation -> {
              callCount.incrementAndGet();
              latch.countDown();
              throw new RuntimeException("Connection failed");
            });

    TimeEntryEvent event = createTestEvent(TimeEntryEvent.EventType.CREATED);

    webhookService.handleTimeEntryEvent(event);

    assertTrue(latch.await(10, TimeUnit.SECONDS), "Should complete 3 attempts");
    Thread.sleep(100);
    assertEquals(3, callCount.get(), "Should retry on exception");
  }

  private TimeEntryEvent createTestEvent(TimeEntryEvent.EventType eventType) {
    TimeEntryDto dto = createTestTimeEntryDto();
    return new TimeEntryEvent(eventType, dto, 1L, "test-correlation-id");
  }

  private TimeEntryDto createTestTimeEntryDto() {
    TimeEntryDto dto = new TimeEntryDto();
    dto.setId(100L);
    dto.setHours(new BigDecimal("2.5"));
    dto.setComments("Test comment");
    dto.setSpentOn(LocalDate.of(2024, 1, 15));
    dto.setProject(new TimeEntryDto.ProjectRef(1L, "Test Project"));
    dto.setUser(new TimeEntryDto.UserRef(2L, "Test User"));
    dto.setActivity(new TimeEntryDto.ActivityRef(9L, "Development"));
    return dto;
  }

  private Webhook createTestWebhook(Long id, String url) {
    Webhook webhook = new Webhook();
    webhook.setId(id);
    webhook.setUrl(url);
    webhook.setEnabled(true);
    webhook.setAllProjects(false);
    return webhook;
  }
}
