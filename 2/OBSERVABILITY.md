# Phase 2: Observability Standards

This document defines the logging, metrics, and tracing standards for the Spring Boot landing zone.

## Overview

The observability stack provides comprehensive visibility into the Spring Boot service through three pillars:

1. **Structured Logging**: JSON-formatted logs with correlation IDs
2. **Metrics**: Prometheus-compatible metrics via Micrometer
3. **Distributed Tracing**: OpenTelemetry-based request tracing

## Structured Logging

### Configuration

Logging is configured via `logback-spring.xml` with profile-specific appenders:

| Profile | Format | Output |
|---------|--------|--------|
| `local` | Plain text | Console |
| `test` | Plain text | Console |
| `production` | JSON (Logstash) | Console + File |

### Log Format

Production logs use the Logstash JSON encoder:

```json
{
  "@timestamp": "2024-01-15T10:30:00.000Z",
  "@version": "1",
  "message": "Created time entry 123 for user 2 on project 1",
  "logger_name": "com.redmine.service.TimeEntryService",
  "thread_name": "http-nio-8080-exec-1",
  "level": "INFO",
  "correlationId": "550e8400-e29b-41d4-a716-446655440000",
  "userId": "2",
  "requestPath": "/time_entries.json",
  "application": "redmine-spring-boot"
}
```

### Correlation IDs

Every request is assigned a correlation ID for end-to-end tracing:

1. **Incoming**: If `X-Correlation-Id` header is present, use it
2. **Generated**: Otherwise, generate a new UUID
3. **Propagated**: Added to MDC for all log statements
4. **Returned**: Included in response header `X-Correlation-Id`

Implementation in `CorrelationIdFilter`:

```java
String correlationId = request.getHeader("X-Correlation-Id");
if (correlationId == null || correlationId.isBlank()) {
    correlationId = UUID.randomUUID().toString();
}
MDC.put("correlationId", correlationId);
response.setHeader("X-Correlation-Id", correlationId);
```

### MDC Context

The following context is automatically added to all log statements:

| Key | Description |
|-----|-------------|
| `correlationId` | Request correlation ID |
| `userId` | Authenticated user ID |
| `requestPath` | HTTP request path |

### Log Levels

| Level | Usage |
|-------|-------|
| `ERROR` | Unexpected errors, exceptions |
| `WARN` | Recoverable issues, deprecations |
| `INFO` | Business events, request completion |
| `DEBUG` | Detailed flow information |
| `TRACE` | Very detailed debugging |

Recommended log level by environment:

| Environment | Root | com.redmine | Hibernate |
|-------------|------|-------------|-----------|
| Local | INFO | DEBUG | DEBUG |
| Test | WARN | DEBUG | WARN |
| Production | INFO | INFO | WARN |

### Logging Best Practices

1. **Use structured logging**: Include relevant context in log messages
2. **Avoid sensitive data**: Never log passwords, API keys, or PII
3. **Use appropriate levels**: Don't log routine operations at INFO
4. **Include identifiers**: Always include entity IDs in log messages

Example:
```java
log.info("Created time entry {} for user {} on project {}", 
    entry.getId(), user.getId(), entry.getProjectId());
```

## Metrics

### Prometheus Endpoint

Metrics are exposed at `/actuator/prometheus` in Prometheus format.

### Built-in Metrics

Spring Boot Actuator provides these metrics automatically:

| Metric | Description |
|--------|-------------|
| `jvm_memory_*` | JVM memory usage |
| `jvm_gc_*` | Garbage collection stats |
| `jvm_threads_*` | Thread pool stats |
| `http_server_requests_*` | HTTP request metrics |
| `hikaricp_*` | Database connection pool |
| `spring_security_*` | Authentication metrics |

### Custom Metrics

Business metrics are added using `@Timed` annotation:

```java
@GetMapping(".json")
@Timed(value = "time_entries.list", description = "List time entries")
public ResponseEntity<TimeEntryListResponse> list(...) {
    // ...
}
```

This generates metrics:
- `time_entries_list_seconds_count`: Request count
- `time_entries_list_seconds_sum`: Total time
- `time_entries_list_seconds_max`: Max time

### Metric Tags

All metrics include these tags:

| Tag | Description |
|-----|-------------|
| `application` | Application name |
| `method` | HTTP method |
| `uri` | Request URI pattern |
| `status` | HTTP status code |
| `outcome` | SUCCESS/CLIENT_ERROR/SERVER_ERROR |

### Histogram Configuration

HTTP request histograms are enabled for percentile calculations:

```yaml
management:
  metrics:
    distribution:
      percentiles-histogram:
        http.server.requests: true
```

### Key Metrics to Monitor

| Metric | Alert Threshold |
|--------|-----------------|
| `http_server_requests_seconds{quantile="0.95"}` | > 500ms |
| `http_server_requests_seconds_count{status="5xx"}` | > 0.1% |
| `hikaricp_connections_active` | > 80% of max |
| `jvm_memory_used_bytes{area="heap"}` | > 80% of max |

## Distributed Tracing

### OpenTelemetry Integration

Tracing is configured via Micrometer Tracing with OpenTelemetry bridge:

```yaml
management:
  tracing:
    sampling:
      probability: ${TRACING_SAMPLE_RATE:1.0}
```

### Trace Propagation

Traces are propagated via W3C Trace Context headers:
- `traceparent`: Trace ID and span ID
- `tracestate`: Vendor-specific trace data

### Span Attributes

Each span includes:

| Attribute | Description |
|-----------|-------------|
| `http.method` | HTTP method |
| `http.url` | Request URL |
| `http.status_code` | Response status |
| `http.user_agent` | Client user agent |
| `db.system` | Database type |
| `db.statement` | SQL query (if enabled) |

### Sampling Configuration

| Environment | Sample Rate |
|-------------|-------------|
| Local | 100% |
| Test | 0% |
| Production | 10% |

### OTLP Export

To export traces to an OpenTelemetry collector:

```yaml
management:
  otlp:
    tracing:
      endpoint: http://otel-collector:4318/v1/traces
```

## Health Checks

### Endpoints

| Endpoint | Description |
|----------|-------------|
| `/actuator/health` | Overall health status |
| `/actuator/health/liveness` | Kubernetes liveness probe |
| `/actuator/health/readiness` | Kubernetes readiness probe |

### Health Indicators

Built-in health indicators:

| Indicator | Checks |
|-----------|--------|
| `db` | Database connectivity |
| `diskSpace` | Available disk space |
| `ping` | Application responsiveness |

### Health Response

```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "validationQuery": "isValid()"
      }
    },
    "diskSpace": {
      "status": "UP",
      "details": {
        "total": 107374182400,
        "free": 85899345920,
        "threshold": 10485760
      }
    },
    "ping": {
      "status": "UP"
    }
  }
}
```

## Alerting Recommendations

### Critical Alerts

| Condition | Action |
|-----------|--------|
| Health status DOWN | Page on-call |
| Error rate > 1% | Page on-call |
| P95 latency > 2s | Page on-call |
| DB connections exhausted | Page on-call |

### Warning Alerts

| Condition | Action |
|-----------|--------|
| Error rate > 0.1% | Notify team |
| P95 latency > 500ms | Notify team |
| DB connections > 80% | Notify team |
| Heap usage > 80% | Notify team |

## Dashboard Recommendations

### Overview Dashboard

- Request rate (requests/second)
- Error rate (%)
- P50/P95/P99 latency
- Active database connections
- JVM heap usage

### Detailed Dashboard

- Request breakdown by endpoint
- Error breakdown by type
- Database query performance
- GC pause times
- Thread pool utilization

## Integration with Existing Tools

### Prometheus

Scrape configuration:
```yaml
scrape_configs:
  - job_name: 'redmine-spring-boot'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets: ['localhost:8080']
```

### Grafana

Import dashboards:
- Spring Boot Statistics (ID: 12900)
- JVM Micrometer (ID: 4701)
- HikariCP (ID: 6083)

### ELK Stack

Logstash input configuration:
```ruby
input {
  file {
    path => "/app/logs/redmine-spring-boot.*.log"
    codec => json
  }
}
```

### Jaeger/Zipkin

Configure OTLP exporter to send traces to Jaeger or Zipkin collector.
