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

## Shadow Mode Operations

Shadow mode enables validation of Spring Boot responses against Rails without affecting production traffic. All requests are handled by Rails, with asynchronous mirroring to Spring Boot for comparison.

### Shadow Mode Flow

```
Client Request
    │
    ▼
┌─────────────────────────────────────┐
│  TimeEntryFacade                    │
│  - Execute Rails request (primary)  │
│  - Measure Rails response time      │
└─────────────────────────────────────┘
    │
    ├──────────────────────────────────┐
    │                                  │ (async)
    ▼                                  ▼
Response to Client          ┌─────────────────────────────────────┐
                            │  Shadow Comparison Thread           │
                            │  - Execute Spring Boot request      │
                            │  - Compare responses                │
                            │  - Record metrics                   │
                            │  - Log differences                  │
                            └─────────────────────────────────────┘
```

### Shadow Mode Log Events

#### shadow_mode_comparison_recorded

Logged after each shadow mode comparison completes.

```json
{
  "event": "shadow_mode_comparison_recorded",
  "match": true,
  "difference_count": 0,
  "current_mismatch_rate": 0.0023,
  "threshold_exceeded": false,
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "timestamp": "2026-01-23T10:30:00.200Z"
}
```

#### mismatch_rate_threshold_exceeded

Logged when the mismatch rate exceeds the configured threshold (default: 1%).

```json
{
  "event": "mismatch_rate_threshold_exceeded",
  "feature_name": "time_entries",
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "current_rate": 0.0156,
  "threshold": 0.01,
  "timestamp": "2026-01-23T10:30:00.200Z"
}
```

#### shadow_mode_error_recorded

Logged when an error occurs during shadow mode execution.

```json
{
  "event": "shadow_mode_error_recorded",
  "error_class": "Integration::SpringBootClient::TimeoutError",
  "error_message": "Request to Spring Boot timed out",
  "total_errors": 5,
  "correlation_id": "550e8400-e29b-41d4-a716-446655440000",
  "timestamp": "2026-01-23T10:30:05.124Z"
}
```

### Shadow Mode Metrics API

The shadow mode metrics are available via the admin API:

```
GET /admin/shadow_mode_metrics.json
```

Response:
```json
{
  "shadow_mode": {
    "metrics": {
      "total_comparisons": 15420,
      "matches": 15350,
      "mismatches": 70,
      "errors": 12,
      "mismatch_rate": 0.0045,
      "current_hour_mismatch_rate": 0.0032,
      "mismatch_rate_threshold": 0.01,
      "threshold_exceeded": false,
      "mismatch_types": {
        "value_mismatch": 45,
        "missing_in_spring": 15,
        "type_mismatch": 10
      },
      "response_times": {
        "rails": { "p50": 12.5, "p90": 25.3, "p95": 32.1, "p99": 45.8, "avg": 15.2 },
        "spring": { "p50": 8.2, "p90": 18.5, "p95": 24.3, "p99": 38.2, "avg": 10.8 },
        "sample_size": 1000
      },
      "uptime_seconds": 86400
    },
    "status": "healthy",
    "recommendation": "Ready for canary rollout at 5%"
  }
}
```

### Shadow Mode Queries

#### Mismatch Rate Over Time

```sql
SELECT 
  DATE_TRUNC('hour', timestamp) as hour,
  COUNT(*) FILTER (WHERE event = 'response_mismatch') as mismatches,
  COUNT(*) FILTER (WHERE event IN ('response_match', 'response_mismatch')) as total,
  ROUND(
    COUNT(*) FILTER (WHERE event = 'response_mismatch') * 100.0 /
    NULLIF(COUNT(*) FILTER (WHERE event IN ('response_match', 'response_mismatch')), 0),
    4
  ) as mismatch_rate_percent
FROM logs
WHERE timestamp > NOW() - INTERVAL '24 hours'
  AND event IN ('response_match', 'response_mismatch')
GROUP BY hour
ORDER BY hour;
```

#### Response Time Comparison

```sql
SELECT 
  'rails' as target,
  PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY rails_duration_ms) as p50,
  PERCENTILE_CONT(0.95) WITHIN GROUP (ORDER BY rails_duration_ms) as p95
FROM shadow_mode_metrics
WHERE timestamp > NOW() - INTERVAL '1 hour'
UNION ALL
SELECT 
  'spring' as target,
  PERCENTILE_CONT(0.50) WITHIN GROUP (ORDER BY spring_duration_ms) as p50,
  PERCENTILE_CONT(0.95) WITHIN GROUP (ORDER BY spring_duration_ms) as p95
FROM shadow_mode_metrics
WHERE timestamp > NOW() - INTERVAL '1 hour';
```

## Canary Rollout Configuration

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `ENABLE_SPRING_BOOT_INTEGRATION` | `false` | Master switch for integration |
| `SHADOW_MODE_ENABLED` | `false` | Enable shadow mode for validation |
| `CANARY_ROLLOUT_PERCENTAGE` | `0` | Percentage of traffic to route to Spring Boot |
| `RESPONSE_COMPARISON_ENABLED` | `false` | Enable response comparison in shadow mode |
| `SPRING_BOOT_URL` | `http://localhost:8080` | Spring Boot service URL |
| `SPRING_BOOT_TIMEOUT` | `5` | Request timeout in seconds |
| `SPRING_BOOT_OPEN_TIMEOUT` | `2` | Connection timeout in seconds |

### Enabling Shadow Mode

```bash
export ENABLE_SPRING_BOOT_INTEGRATION=true
export SHADOW_MODE_ENABLED=true
export RESPONSE_COMPARISON_ENABLED=true
```

### Enabling 5% Canary Rollout

```bash
export ENABLE_SPRING_BOOT_INTEGRATION=true
export SHADOW_MODE_ENABLED=false
export CANARY_ROLLOUT_PERCENTAGE=5
```

### Programmatic Configuration

```ruby
# Enable shadow mode
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :shadow_mode
})
FeatureFlagService.instance.set_flag(:spring_boot_shadow_mode, { enabled: true })
FeatureFlagService.instance.set_flag(:spring_boot_response_comparison, { enabled: true })

# Enable 5% canary rollout
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 5
})
```

## Rollback Procedures

### Immediate Rollback (Emergency)

Use this procedure when you need to immediately stop all Spring Boot traffic due to critical issues.

**Option 1: Environment Variable (Requires Restart)**

```bash
export ENABLE_SPRING_BOOT_INTEGRATION=false
# Restart application
```

**Option 2: API Call (No Restart Required)**

```bash
curl -X PUT "https://your-app.com/admin/feature_flags/routing_time_entries.json" \
  -H "Content-Type: application/json" \
  -H "X-Redmine-API-Key: YOUR_ADMIN_API_KEY" \
  -d '{"enabled": false, "strategy": "rails_only"}'
```

**Option 3: Rails Console**

```ruby
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: false,
  strategy: :rails_only
})
```

**Option 4: Reset All Flags**

```ruby
FeatureFlagService.instance.reset_to_defaults!
```

### Gradual Rollback

Use this procedure when you want to reduce traffic gradually while monitoring.

```ruby
# Step 1: Reduce from current percentage to 10%
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 10
})

# Monitor for 15 minutes

# Step 2: Reduce to 5%
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 5
})

# Monitor for 15 minutes

# Step 3: Switch to shadow mode (no production impact)
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :shadow_mode
})

# Step 4: Disable completely if needed
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: false
})
```

### Circuit Breaker Recovery

If the circuit breaker is open due to Spring Boot failures:

**Check Status:**
```bash
curl "https://your-app.com/admin/circuit_breaker_status.json" \
  -H "X-Redmine-API-Key: YOUR_ADMIN_API_KEY"
```

**Manual Reset:**
```bash
curl -X POST "https://your-app.com/admin/reset_circuit_breaker.json" \
  -H "X-Redmine-API-Key: YOUR_ADMIN_API_KEY"
```

**Rails Console:**
```ruby
SpringBootClient.instance.instance_variable_get(:@circuit_breaker).reset!
```

### Rollback Checklist

Before rolling back, verify:

1. [ ] Identify the issue (check logs for `response_mismatch`, `facade_fallback_triggered`, `circuit_breaker_state_change`)
2. [ ] Determine rollback scope (full rollback vs. percentage reduction)
3. [ ] Execute rollback command
4. [ ] Verify routing decisions show `route_to_rails` in logs
5. [ ] Monitor error rates return to baseline
6. [ ] Document incident for post-mortem

### Post-Rollback Actions

1. **Investigate Root Cause**
   - Review `response_mismatch` logs for patterns
   - Check Spring Boot application logs
   - Compare response payloads

2. **Reset Shadow Mode Metrics**
   ```ruby
   ShadowModeMetrics.instance.reset!
   ```

3. **Re-enable Shadow Mode for Validation**
   ```ruby
   FeatureFlagService.instance.set_flag(:routing_time_entries, {
     enabled: true,
     strategy: :shadow_mode
   })
   ```

4. **Monitor for 24-48 Hours**
   - Target: < 1% mismatch rate
   - Review all mismatch types
   - Fix identified issues

5. **Resume Canary Rollout**
   - Start at lower percentage than before
   - Increase gradually with monitoring
