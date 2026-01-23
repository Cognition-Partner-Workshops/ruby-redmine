package com.redmine.util;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

@Service
public class AuditService {

  private static final Logger log = LoggerFactory.getLogger(AuditService.class);

  public static final String ACTION_MDC_KEY = "action";
  public static final String ENTITY_TYPE_MDC_KEY = "entityType";
  public static final String ENTITY_ID_MDC_KEY = "entityId";
  public static final String USER_ID_MDC_KEY = "userId";

  private final MeterRegistry meterRegistry;
  private final Map<String, Counter> auditCounters = new ConcurrentHashMap<>();
  private final Map<String, Timer> auditTimers = new ConcurrentHashMap<>();

  public AuditService(MeterRegistry meterRegistry) {
    this.meterRegistry = meterRegistry;
  }

  public void logCreate(String entityType, Long entityId, Long userId) {
    logAuditEvent(AuditAction.CREATED, entityType, entityId, userId, null);
  }

  public void logCreate(
      String entityType, Long entityId, Long userId, Map<String, Object> details) {
    logAuditEvent(AuditAction.CREATED, entityType, entityId, userId, details);
  }

  public void logUpdate(String entityType, Long entityId, Long userId) {
    logAuditEvent(AuditAction.UPDATED, entityType, entityId, userId, null);
  }

  public void logUpdate(
      String entityType, Long entityId, Long userId, Map<String, Object> details) {
    logAuditEvent(AuditAction.UPDATED, entityType, entityId, userId, details);
  }

  public void logDelete(String entityType, Long entityId, Long userId) {
    logAuditEvent(AuditAction.DELETED, entityType, entityId, userId, null);
  }

  public void logDelete(
      String entityType, Long entityId, Long userId, Map<String, Object> details) {
    logAuditEvent(AuditAction.DELETED, entityType, entityId, userId, details);
  }

  public void logRead(String entityType, Long entityId, Long userId) {
    logAuditEvent(AuditAction.READ, entityType, entityId, userId, null);
  }

  public <T> T timedOperation(String operationName, TimedOperation<T> operation) {
    Instant start = Instant.now();
    Timer timer = getOrCreateTimer(operationName);
    Timer.Sample sample = Timer.start(meterRegistry);

    try {
      T result = operation.execute();
      sample.stop(timer);
      return result;
    } catch (Exception e) {
      long durationMs = Duration.between(start, Instant.now()).toMillis();
      log.error("Operation {} failed after {}ms: {}", operationName, durationMs, e.getMessage());
      throw e;
    }
  }

  private void logAuditEvent(
      AuditAction action,
      String entityType,
      Long entityId,
      Long userId,
      Map<String, Object> details) {

    String actionString = entityType.toLowerCase() + "." + action.name().toLowerCase();

    MDC.put(ACTION_MDC_KEY, actionString);
    MDC.put(ENTITY_TYPE_MDC_KEY, entityType);
    if (entityId != null) {
      MDC.put(ENTITY_ID_MDC_KEY, String.valueOf(entityId));
    }
    if (userId != null) {
      MDC.put(USER_ID_MDC_KEY, String.valueOf(userId));
    }

    try {
      if (details != null && !details.isEmpty()) {
        log.info(
            "Audit event: action={} entityType={} entityId={} userId={} details={}",
            actionString,
            entityType,
            entityId,
            userId,
            details);
      } else {
        log.info(
            "Audit event: action={} entityType={} entityId={} userId={}",
            actionString,
            entityType,
            entityId,
            userId);
      }

      incrementAuditCounter(entityType, action);
    } finally {
      MDC.remove(ACTION_MDC_KEY);
      MDC.remove(ENTITY_TYPE_MDC_KEY);
      MDC.remove(ENTITY_ID_MDC_KEY);
      MDC.remove(USER_ID_MDC_KEY);
    }
  }

  private void incrementAuditCounter(String entityType, AuditAction action) {
    String counterKey = entityType.toLowerCase() + "_" + action.name().toLowerCase();
    Counter counter =
        auditCounters.computeIfAbsent(
            counterKey,
            key ->
                Counter.builder("audit.events")
                    .description("Count of audit events")
                    .tag("entity_type", entityType.toLowerCase())
                    .tag("action", action.name().toLowerCase())
                    .register(meterRegistry));
    counter.increment();
  }

  private Timer getOrCreateTimer(String operationName) {
    return auditTimers.computeIfAbsent(
        operationName,
        key ->
            Timer.builder("audit.operation.duration")
                .description("Duration of audited operations")
                .tag("operation", operationName)
                .register(meterRegistry));
  }

  public enum AuditAction {
    CREATED,
    UPDATED,
    DELETED,
    READ
  }

  @FunctionalInterface
  public interface TimedOperation<T> {
    T execute();
  }
}
