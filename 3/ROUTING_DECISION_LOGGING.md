# Phase 3: Routing Decision Logging and Observability

This document describes the observability infrastructure for tracking routing decisions, request flows, and integration health during the strangler fig migration.

## Overview

The integration layer provides comprehensive structured logging for all routing decisions, Spring Boot interactions, and fallback events. All logs are JSON-formatted with correlation IDs for distributed tracing.

## Correlation ID Propagation

### Request Flow

```
Client Request
    │
    ▼
┌─────────────────────────────────────┐
│  CorrelationIdMiddleware            │
│  - Extract or generate correlation_id│
│  - Store in Thread.current          │
│  - Add to response headers          │
└─────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────┐
│  TimelogController                  │
│  - Access via Thread.current        │
│  - Pass to facade                   │
└─────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────┐
│  TimeEntryFacade                    │
│  - Include in routing decision      │
│  - Pass to Spring Boot client       │
└─────────────────────────────────────┘
    │
    ▼
┌─────────────────────────────────────┐
│  SpringBootClient                   │
│  - Add X-Correlation-ID header      │
│  - Log with correlation_id          │
└─────────────────────────────────────┘
    │
    ▼
Spring Boot Service
```

### Headers

| Header | Direction | Description |
|--------|-----------|-------------|
| `X-Correlation-ID` | Request/Response | Unique identifier for request chain |
| `X-Request-ID` | Request/Response | Rails request identifier |
| `X-Source` | Request | Identifies request origin (`rails-facade`) |

## Log Events

### request_started

Logged when a request enters the middleware.

```json
{
  "event": "request_started",
  "method": "GET",
  "path": "/time_entries.json",
  "query_string": "project_id=1",
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "request_id": "abc123",
  "remote_ip": "192.168.1.1",
  "user_agent": "Mozilla/5.0...",
  "timestamp": "2026-01-23T10:30:00.123Z"
}
```

### request_completed

Logged when a request completes.

```json
{
  "event": "request_completed",
  "method": "GET",
  "path": "/time_entries.json",
  "status": 200,
  "duration_ms": 45.23,
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "request_id": "abc123",
  "timestamp": "2026-01-23T10:30:00.168Z"
}
```

### routing_decision

Logged when a routing decision is made.

```json
{
  "event": "routing_decision",
  "feature_name": "time_entries",
  "outcome": "route_to_spring_with_fallback",
  "reason": "percentage_rollout_10_in_bucket",
  "user_id": 123,
  "tenant_id": "tenant_alpha",
  "project_id": 1,
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "duration_ms": 0.15,
  "timestamp": "2026-01-23T10:30:00.124Z"
}
```

**Possible Outcomes:**
- `route_to_rails` - Request handled by Rails
- `route_to_spring` - Request routed to Spring Boot (no fallback)
- `route_to_spring_with_fallback` - Request routed to Spring Boot with Rails fallback
- `shadow_mode` - Request handled by Rails, mirrored to Spring Boot

**Possible Reasons:**
- `strategy_rails_only` - Feature flag set to Rails only
- `strategy_spring_only` - Feature flag set to Spring only
- `strategy_spring_with_fallback` - Feature flag set to Spring with fallback
- `strategy_shadow_mode` - Feature flag set to shadow mode
- `circuit_breaker_open` - Circuit breaker prevented Spring Boot call
- `percentage_rollout_N_in_bucket` - User in rollout bucket
- `percentage_rollout_N_out_of_bucket` - User not in rollout bucket

### spring_boot_request_completed

Logged when a Spring Boot request completes successfully.

```json
{
  "event": "spring_boot_request_completed",
  "method": "GET",
  "path": "/time_entries.json",
  "status_code": 200,
  "duration_ms": 32.45,
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "timestamp": "2026-01-23T10:30:00.156Z"
}
```

### spring_boot_request_failed

Logged when a Spring Boot request fails.

```json
{
  "event": "spring_boot_request_failed",
  "method": "GET",
  "path": "/time_entries.json",
  "failure_type": "timeout",
  "duration_ms": 5000.00,
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "error_class": "Net::ReadTimeout",
  "error_message": "Request to Spring Boot timed out",
  "timestamp": "2026-01-23T10:30:05.124Z"
}
```

**Failure Types:**
- `timeout` - Request timed out
- `connection_failed` - Could not connect to Spring Boot
- `circuit_open` - Circuit breaker prevented request

### facade_execution_success

Logged when facade successfully executes a request.

```json
{
  "event": "facade_execution_success",
  "target": "spring",
  "feature_name": "time_entries",
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "duration_ms": 35.67,
  "timestamp": "2026-01-23T10:30:00.160Z"
}
```

### facade_fallback_triggered

Logged when fallback to Rails is triggered.

```json
{
  "event": "facade_fallback_triggered",
  "feature_name": "time_entries",
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "error_class": "Integration::SpringBootClient::TimeoutError",
  "error_message": "Request to Spring Boot timed out",
  "duration_ms": 5000.00,
  "timestamp": "2026-01-23T10:30:05.124Z"
}
```

### circuit_breaker_state_change

Logged when circuit breaker state changes.

```json
{
  "event": "circuit_breaker_state_change",
  "circuit_name": "spring_boot",
  "old_state": "closed",
  "new_state": "open",
  "reason": "failure_threshold_reached",
  "failure_count": 5,
  "timestamp": "2026-01-23T10:30:05.125Z"
}
```

**States:**
- `closed` - Normal operation, requests allowed
- `open` - Failures exceeded threshold, requests blocked
- `half_open` - Testing if service recovered

**Reasons:**
- `failure_threshold_reached` - Too many failures
- `failure_in_half_open` - Test request failed
- `successful_request_in_half_open` - Test request succeeded
- `recovery_timeout_elapsed` - Time to try again
- `manual_reset` - Manually reset by admin

### response_mismatch

Logged when Spring Boot response differs from Rails in shadow mode.

```json
{
  "event": "response_mismatch",
  "feature_name": "time_entries",
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "differences": [
    {
      "type": "value_mismatch",
      "path": "time_entry.hours",
      "rails_value": 2.5,
      "spring_value": 2.50
    }
  ],
  "timestamp": "2026-01-23T10:30:00.200Z"
}
```

### response_match

Logged when Spring Boot response matches Rails in shadow mode.

```json
{
  "event": "response_match",
  "feature_name": "time_entries",
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "timestamp": "2026-01-23T10:30:00.200Z"
}
```

### feature_flag_changed

Logged when a feature flag is modified.

```json
{
  "event": "feature_flag_changed",
  "flag_name": "routing_time_entries",
  "old_enabled": false,
  "new_enabled": true,
  "old_strategy": "rails_only",
  "new_strategy": "spring_with_fallback",
  "old_percentage": 0,
  "new_percentage": 10,
  "timestamp": "2026-01-23T10:30:00.000Z"
}
```

## Log Aggregation Queries

### Routing Decision Distribution

```sql
SELECT 
  outcome,
  reason,
  COUNT(*) as count,
  COUNT(*) * 100.0 / SUM(COUNT(*)) OVER () as percentage
FROM logs
WHERE event = 'routing_decision'
  AND timestamp > NOW() - INTERVAL '1 hour'
GROUP BY outcome, reason
ORDER BY count DESC;
```

### Fallback Rate

```sql
SELECT 
  DATE_TRUNC('minute', timestamp) as minute,
  COUNT(*) FILTER (WHERE event = 'facade_fallback_triggered') as fallbacks,
  COUNT(*) FILTER (WHERE event = 'routing_decision' AND outcome LIKE 'route_to_spring%') as spring_requests,
  ROUND(
    COUNT(*) FILTER (WHERE event = 'facade_fallback_triggered') * 100.0 /
    NULLIF(COUNT(*) FILTER (WHERE event = 'routing_decision' AND outcome LIKE 'route_to_spring%'), 0),
    2
  ) as fallback_rate
FROM logs
WHERE timestamp > NOW() - INTERVAL '1 hour'
GROUP BY minute
ORDER BY minute;
```

### Spring Boot Latency Percentiles

```sql
SELECT 
  PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY duration_ms) as p50,
  PERCENTILE_CONT(0.90) WITHIN GROUP (ORDER BY duration_ms) as p90,
  PERCENTILE_CONT(0.95) WITHIN GROUP (ORDER BY duration_ms) as p95,
  PERCENTILE_CONT(0.99) WITHIN GROUP (ORDER BY duration_ms) as p99
FROM logs
WHERE event = 'spring_boot_request_completed'
  AND timestamp > NOW() - INTERVAL '1 hour';
```

### Circuit Breaker Events

```sql
SELECT 
  timestamp,
  old_state,
  new_state,
  reason,
  failure_count
FROM logs
WHERE event = 'circuit_breaker_state_change'
  AND timestamp > NOW() - INTERVAL '24 hours'
ORDER BY timestamp DESC;
```

### Response Mismatch Analysis

```sql
SELECT 
  differences->>'type' as mismatch_type,
  differences->>'path' as field_path,
  COUNT(*) as count
FROM logs,
  LATERAL jsonb_array_elements(differences::jsonb) as differences
WHERE event = 'response_mismatch'
  AND timestamp > NOW() - INTERVAL '24 hours'
GROUP BY mismatch_type, field_path
ORDER BY count DESC;
```

## Alerting Rules

### High Fallback Rate

```yaml
alert: HighFallbackRate
expr: |
  sum(rate(logs_total{event="facade_fallback_triggered"}[5m])) /
  sum(rate(logs_total{event="routing_decision",outcome=~"route_to_spring.*"}[5m])) > 0.05
for: 5m
labels:
  severity: warning
annotations:
  summary: "High fallback rate to Rails"
  description: "Fallback rate is {{ $value | humanizePercentage }}"
```

### Circuit Breaker Open

```yaml
alert: CircuitBreakerOpen
expr: |
  logs_total{event="circuit_breaker_state_change",new_state="open"} > 0
for: 1m
labels:
  severity: critical
annotations:
  summary: "Circuit breaker opened"
  description: "Spring Boot circuit breaker is open"
```

### Spring Boot Latency High

```yaml
alert: SpringBootLatencyHigh
expr: |
  histogram_quantile(0.95, rate(spring_boot_request_duration_seconds_bucket[5m])) > 1
for: 5m
labels:
  severity: warning
annotations:
  summary: "Spring Boot P95 latency high"
  description: "P95 latency is {{ $value | humanizeDuration }}"
```

### Response Mismatch Rate High

```yaml
alert: ResponseMismatchRateHigh
expr: |
  sum(rate(logs_total{event="response_mismatch"}[5m])) /
  sum(rate(logs_total{event=~"response_match|response_mismatch"}[5m])) > 0.01
for: 10m
labels:
  severity: warning
annotations:
  summary: "High response mismatch rate"
  description: "Mismatch rate is {{ $value | humanizePercentage }}"
```

## Dashboard Panels

### Recommended Grafana Dashboard

1. **Routing Distribution** (Pie Chart)
   - Shows percentage of requests to Rails vs Spring Boot

2. **Request Rate by Target** (Time Series)
   - Rails requests/sec
   - Spring Boot requests/sec
   - Fallback requests/sec

3. **Spring Boot Latency** (Heatmap)
   - Request duration distribution over time

4. **Fallback Rate** (Time Series)
   - Percentage of Spring Boot requests that fell back to Rails

5. **Circuit Breaker Status** (Stat)
   - Current state: closed/open/half_open

6. **Response Match Rate** (Gauge)
   - Percentage of matching responses in shadow mode

7. **Error Rate by Type** (Stacked Bar)
   - Timeout errors
   - Connection errors
   - HTTP errors

## Debugging with Correlation IDs

### Tracing a Request

1. Get correlation ID from response header or logs
2. Search logs for all events with that correlation ID:

```bash
grep "550e8400-e29b-41d4-a716-446655440000" /var/log/redmine/production.log
```

3. Events will show the complete request flow:
   - `request_started` - Request received
   - `routing_decision` - Where to route
   - `spring_boot_request_completed` or `spring_boot_request_failed` - Spring Boot result
   - `facade_fallback_triggered` (if applicable) - Fallback occurred
   - `request_completed` - Final response

### Example Trace

```
10:30:00.123 request_started correlation_id=550e8400... path=/time_entries.json
10:30:00.124 routing_decision correlation_id=550e8400... outcome=route_to_spring_with_fallback
10:30:00.125 spring_boot_request correlation_id=550e8400... method=GET path=/time_entries.json
10:30:00.156 spring_boot_request_completed correlation_id=550e8400... status_code=200 duration_ms=31
10:30:00.160 facade_execution_success correlation_id=550e8400... target=spring
10:30:00.168 request_completed correlation_id=550e8400... status=200 duration_ms=45
```

## Configuration

### Enable Structured Logging

Add to `config/environments/production.rb`:

```ruby
config.log_formatter = proc do |severity, datetime, progname, msg|
  if msg.is_a?(String) && msg.start_with?('{')
    "#{msg}\n"
  else
    JSON.generate(
      level: severity,
      timestamp: datetime.iso8601(3),
      message: msg.to_s
    ) + "\n"
  end
end
```

### Log Level Configuration

```ruby
# config/initializers/integration_facade.rb
Rails.logger.level = Logger::INFO  # Default for production

# Enable debug logging for troubleshooting
Rails.logger.level = Logger::DEBUG if ENV['DEBUG_INTEGRATION'] == 'true'
```
