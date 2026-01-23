# Phase 3: Feature Flags Documentation

This document describes the feature flag system used to control routing between Rails and Spring Boot during the strangler fig migration.

## Overview

The feature flag system provides fine-grained control over request routing, enabling gradual migration with safe rollback capabilities. Flags can be configured per-tenant, per-user, or as percentage-based rollouts.

## Flag Definitions

### routing_time_entries

Controls whether time entry API requests are routed to Spring Boot.

| Property | Value |
|----------|-------|
| Default State | `disabled` |
| Strategy | `rails_only` |
| Rollout Percentage | `0` |
| Description | Route time entry requests to Spring Boot |

**Configuration Options:**

```ruby
{
  enabled: true,
  strategy: :spring_with_fallback,  # or :rails_only, :spring_only, :shadow_mode, :percentage_rollout
  rollout_percentage: 10,           # 0-100, used with :percentage_rollout strategy
  enabled_tenants: ['tenant_1'],    # List of tenant IDs, or ['*'] for all
  enabled_users: ['123', '456']     # List of user IDs for targeted rollout
}
```

### spring_boot_shadow_mode

Enables shadow mode where requests are mirrored to Spring Boot without affecting the response.

| Property | Value |
|----------|-------|
| Default State | `disabled` |
| Strategy | `shadow_mode` |
| Description | Mirror requests to Spring Boot without affecting responses |

**Use Case:** Validate Spring Boot implementation before routing real traffic.

### spring_boot_fallback_enabled

Controls whether Rails fallback is enabled when Spring Boot fails.

| Property | Value |
|----------|-------|
| Default State | `enabled` |
| Description | Enable fallback to Rails when Spring Boot fails |

**Important:** Keep this enabled during migration to ensure service continuity.

### spring_boot_response_comparison

Enables response comparison between Rails and Spring Boot in shadow mode.

| Property | Value |
|----------|-------|
| Default State | `disabled` |
| Description | Compare Spring Boot responses with Rails responses in shadow mode |

**Use Case:** Identify response format differences before full migration.

### correlation_id_propagation

Controls whether correlation IDs are propagated to Spring Boot.

| Property | Value |
|----------|-------|
| Default State | `enabled` |
| Description | Propagate correlation IDs to Spring Boot |

## Routing Strategies

### rails_only (Default)

All requests are handled by Rails. Spring Boot is not called.

```
Request → Rails → Response
```

### spring_only

All requests are routed to Spring Boot. No fallback to Rails.

```
Request → Spring Boot → Response
```

**Warning:** Only use after thorough testing. No safety net if Spring Boot fails.

### spring_with_fallback

Requests are routed to Spring Boot with automatic fallback to Rails on failure.

```
Request → Spring Boot → Response
           ↓ (on failure)
         Rails → Response
```

**Recommended for:** Initial production rollout.

### shadow_mode

Requests are handled by Rails, with a copy sent to Spring Boot asynchronously.

```
Request → Rails → Response
           ↓ (async)
         Spring Boot → (logged, not returned)
```

**Use Case:** Validate Spring Boot behavior without user impact.

### percentage_rollout

A percentage of requests are routed to Spring Boot based on user ID hash.

```
Request → [Hash(user_id) % 100 < percentage?]
           ↓ Yes                    ↓ No
         Spring Boot              Rails
```

**Deterministic:** Same user always gets same routing decision.

## Configuration Examples

### Enable Shadow Mode for Testing

```ruby
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :shadow_mode
})

FeatureFlagService.instance.set_flag(:spring_boot_shadow_mode, {
  enabled: true
})

FeatureFlagService.instance.set_flag(:spring_boot_response_comparison, {
  enabled: true
})
```

### Enable 5% Canary Rollout

```ruby
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 5
})
```

### Enable for Specific Tenants

```ruby
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :spring_with_fallback,
  enabled_tenants: ['tenant_alpha', 'tenant_beta']
})
```

### Enable for Specific Users (Beta Testing)

```ruby
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :spring_with_fallback,
  enabled_users: ['123', '456', '789']
})
```

### Full Migration (100% Traffic)

```ruby
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :spring_with_fallback,
  rollout_percentage: 100
})
```

## Rollback Procedures

### Immediate Rollback (Emergency)

Disable all Spring Boot routing immediately:

```ruby
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: false,
  strategy: :rails_only
})
```

Or reset all flags to defaults:

```ruby
FeatureFlagService.instance.reset_to_defaults!
```

### Gradual Rollback

Reduce rollout percentage incrementally:

```ruby
# From 50% to 25%
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 25
})

# Monitor for 1 hour, then to 10%
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 10
})

# Finally disable
FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: false
})
```

### Circuit Breaker Reset

If the circuit breaker is open due to Spring Boot failures:

```ruby
SpringBootClient.instance.instance_variable_get(:@circuit_breaker).reset!
```

## Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `ENABLE_SPRING_BOOT_INTEGRATION` | `false` | Master switch for integration |
| `SPRING_BOOT_URL` | `http://localhost:8080` | Spring Boot service URL |
| `SPRING_BOOT_TIMEOUT` | `5` | Request timeout in seconds |
| `SPRING_BOOT_OPEN_TIMEOUT` | `2` | Connection timeout in seconds |

## Admin API Endpoints

### View Integration Status

```
GET /admin/integration_status.json
```

Response:
```json
{
  "spring_boot": {
    "healthy": true,
    "circuit_breaker": "closed"
  },
  "feature_flags": {
    "routing_time_entries": {
      "enabled": false,
      "strategy": "rails_only"
    }
  }
}
```

### View Feature Flags

```
GET /admin/feature_flags.json
```

### Update Feature Flag

```
PUT /admin/feature_flags/:flag_name.json
Content-Type: application/json

{
  "enabled": true,
  "strategy": "spring_with_fallback",
  "rollout_percentage": 10
}
```

### Reset Circuit Breaker

```
POST /admin/reset_circuit_breaker.json
```

## Monitoring and Alerts

### Key Metrics to Monitor

1. **Routing Decision Distribution**
   - Track percentage of requests routed to each target
   - Alert if Spring Boot routing drops unexpectedly

2. **Fallback Rate**
   - Track how often fallback to Rails is triggered
   - Alert if fallback rate exceeds 5%

3. **Circuit Breaker State**
   - Monitor circuit breaker state changes
   - Alert when circuit opens

4. **Response Comparison Results**
   - Track match/mismatch rate in shadow mode
   - Alert if mismatch rate exceeds 1%

### Log Events to Monitor

```
event: routing_decision
event: facade_fallback_triggered
event: circuit_breaker_state_change
event: response_mismatch
```

## Migration Checklist

### Pre-Migration

- [ ] Enable shadow mode and response comparison
- [ ] Run for at least 24 hours
- [ ] Verify response match rate > 99%
- [ ] Review any mismatches and fix

### Canary Phase

- [ ] Enable 5% rollout with fallback
- [ ] Monitor error rates for 24 hours
- [ ] Increase to 10%, monitor 24 hours
- [ ] Increase to 25%, monitor 24 hours

### Full Migration

- [ ] Increase to 50%, monitor 24 hours
- [ ] Increase to 100%, monitor 48 hours
- [ ] Disable fallback (optional, after 2 weeks stable)

### Post-Migration

- [ ] Remove Rails time entry code (after 4 weeks stable)
- [ ] Update documentation
- [ ] Archive feature flags
