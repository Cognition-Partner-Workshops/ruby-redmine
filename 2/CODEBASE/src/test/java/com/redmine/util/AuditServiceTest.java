package com.redmine.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class AuditServiceTest {

  private MeterRegistry meterRegistry;
  private AuditService auditService;

  @BeforeEach
  void setUp() {
    meterRegistry = new SimpleMeterRegistry();
    auditService = new AuditService(meterRegistry);
    MDC.clear();
  }

  @Test
  void logCreate_shouldLogAuditEventAndIncrementCounter() {
    auditService.logCreate("TimeEntry", 123L, 456L);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "created")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void logCreate_withDetails_shouldLogAuditEventWithDetails() {
    Map<String, Object> details = new HashMap<>();
    details.put("hours", 8.0);
    details.put("project_id", 1L);

    auditService.logCreate("TimeEntry", 123L, 456L, details);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "created")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void logUpdate_shouldLogAuditEventAndIncrementCounter() {
    auditService.logUpdate("TimeEntry", 123L, 456L);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "updated")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void logUpdate_withDetails_shouldLogAuditEventWithDetails() {
    Map<String, Object> details = new HashMap<>();
    details.put("old_hours", 4.0);
    details.put("new_hours", 8.0);

    auditService.logUpdate("TimeEntry", 123L, 456L, details);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "updated")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void logDelete_shouldLogAuditEventAndIncrementCounter() {
    auditService.logDelete("TimeEntry", 123L, 456L);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "deleted")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void logDelete_withDetails_shouldLogAuditEventWithDetails() {
    Map<String, Object> details = new HashMap<>();
    details.put("reason", "user_requested");

    auditService.logDelete("TimeEntry", 123L, 456L, details);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "deleted")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void logRead_shouldLogAuditEventAndIncrementCounter() {
    auditService.logRead("TimeEntry", 123L, 456L);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "read")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void multipleEvents_shouldIncrementCounterCorrectly() {
    auditService.logCreate("TimeEntry", 1L, 100L);
    auditService.logCreate("TimeEntry", 2L, 100L);
    auditService.logCreate("TimeEntry", 3L, 100L);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "created")
            .counter();

    assertNotNull(counter);
    assertEquals(3.0, counter.count());
  }

  @Test
  void differentEntityTypes_shouldHaveSeparateCounters() {
    auditService.logCreate("TimeEntry", 1L, 100L);
    auditService.logCreate("Project", 2L, 100L);
    auditService.logCreate("Issue", 3L, 100L);

    Counter timeEntryCounter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "created")
            .counter();
    Counter projectCounter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "project")
            .tag("action", "created")
            .counter();
    Counter issueCounter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "issue")
            .tag("action", "created")
            .counter();

    assertNotNull(timeEntryCounter);
    assertNotNull(projectCounter);
    assertNotNull(issueCounter);
    assertEquals(1.0, timeEntryCounter.count());
    assertEquals(1.0, projectCounter.count());
    assertEquals(1.0, issueCounter.count());
  }

  @Test
  void timedOperation_shouldExecuteAndRecordMetrics() {
    String result =
        auditService.timedOperation(
            "test_operation",
            () -> {
              return "success";
            });

    assertEquals("success", result);
    assertNotNull(
        meterRegistry.find("audit.operation.duration").tag("operation", "test_operation").timer());
  }

  @Test
  void mdcContext_shouldBeClearedAfterLogging() {
    auditService.logCreate("TimeEntry", 123L, 456L);

    assertNull(MDC.get(AuditService.ACTION_MDC_KEY));
    assertNull(MDC.get(AuditService.ENTITY_TYPE_MDC_KEY));
    assertNull(MDC.get(AuditService.ENTITY_ID_MDC_KEY));
    assertNull(MDC.get(AuditService.USER_ID_MDC_KEY));
  }

  @Test
  void logCreate_withNullEntityId_shouldHandleGracefully() {
    auditService.logCreate("TimeEntry", null, 456L);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "created")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }

  @Test
  void logCreate_withNullUserId_shouldHandleGracefully() {
    auditService.logCreate("TimeEntry", 123L, null);

    Counter counter =
        meterRegistry
            .find("audit.events")
            .tag("entity_type", "timeentry")
            .tag("action", "created")
            .counter();

    assertNotNull(counter);
    assertEquals(1.0, counter.count());
  }
}
