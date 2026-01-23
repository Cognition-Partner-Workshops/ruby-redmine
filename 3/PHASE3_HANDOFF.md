# Phase 3: Handoff Document

This document provides guidance for Phase 4 agents to plug in migrated components and complete the strangler fig migration.

## Overview

Phase 3 has established the seam infrastructure in Rails that enables safe, incremental routing of requests to Spring Boot. The integration layer provides feature flags, circuit breakers, correlation ID propagation, and comprehensive observability.

## Phase 3 Deliverables Summary

| Artifact | Location | Description |
|----------|----------|-------------|
| Integration Facade | `3/INTEGRATION_FACADE/` | Ruby modules for routing and integration |
| Feature Flags Doc | `3/FEATURE_FLAGS.md` | Flag definitions, semantics, rollback procedures |
| Rails Seams Doc | `3/RAILS_SEAMS.md` | Seam architecture and usage guide |
| Routing Logging Doc | `3/ROUTING_DECISION_LOGGING.md` | Observability and monitoring guide |
| This Document | `3/PHASE3_HANDOFF.md` | Handoff for Phase 4 |

## Integration Facade Components

### Core Components

| Component | File | Purpose |
|-----------|------|---------|
| SpringBootClient | `spring_boot_client.rb` | HTTP client with circuit breaker |
| CircuitBreaker | `circuit_breaker.rb` | Failure isolation |
| FeatureFlagService | `feature_flag_service.rb` | Routing control |
| RoutingDecisionService | `routing_decision_service.rb` | Decision logic |
| TimeEntryFacade | `time_entry_facade.rb` | Time entry operations |
| ResponseComparator | `response_comparator.rb` | Shadow mode comparison |
| CorrelationIdMiddleware | `correlation_id_middleware.rb` | Request tracing |
| IntegrationLogger | `integration_logger.rb` | Structured logging |
| TimelogControllerConcern | `timelog_controller_concern.rb` | Controller integration |
| AdminControllerConcern | `admin_controller_concern.rb` | Admin endpoints |
| Initializer | `initializer.rb` | Setup and configuration |

### Component Dependencies

```
CorrelationIdMiddleware
         │
         ▼
TimelogController + TimelogControllerConcern
         │
         ▼
    TimeEntryFacade
         │
    ┌────┴────┐
    ▼         ▼
RoutingDecisionService    SpringBootClient
    │                          │
    ▼                          ▼
FeatureFlagService        CircuitBreaker
```

## Phase 4 Work Items

### WI-4.1: Enable Integration in Production

**Description:** Deploy the integration layer to production environment.

**Steps:**

1. Create initializer file:
```ruby
# config/initializers/integration_facade.rb
if Rails.env.production? || ENV['ENABLE_SPRING_BOOT_INTEGRATION'] == 'true'
  Integration.setup!
end
```

2. Configure environment variables:
```bash
ENABLE_SPRING_BOOT_INTEGRATION=true
SPRING_BOOT_URL=http://spring-boot-service:8080
SPRING_BOOT_TIMEOUT=5
SPRING_BOOT_OPEN_TIMEOUT=2
```

3. Include controller concern:
```ruby
# app/controllers/timelog_controller.rb
class TimelogController < ApplicationController
  include Integration::TimelogControllerConcern if defined?(Integration::TimelogControllerConcern)
  # ... existing code ...
end
```

**Acceptance Criteria:**
- [ ] Integration layer loads without errors
- [ ] Middleware is inserted correctly
- [ ] Feature flags are accessible
- [ ] Health check endpoint works

### WI-4.2: Shadow Mode Validation

**Description:** Run shadow mode to validate Spring Boot responses match Rails.

**Steps:**

1. Enable shadow mode:
```ruby
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :shadow_mode
})

Integration::FeatureFlagService.instance.set_flag(:spring_boot_shadow_mode, {
  enabled: true
})

Integration::FeatureFlagService.instance.set_flag(:spring_boot_response_comparison, {
  enabled: true
})
```

2. Monitor logs for `response_mismatch` events
3. Fix any discrepancies in Spring Boot implementation
4. Run until mismatch rate < 1% for 24 hours

**Acceptance Criteria:**
- [ ] Shadow mode running for 24+ hours
- [ ] Response mismatch rate < 1%
- [ ] No errors in shadow mode execution
- [ ] All mismatches documented and addressed

### WI-4.3: Canary Rollout

**Description:** Gradually shift traffic to Spring Boot.

**Rollout Schedule:**

| Phase | Percentage | Duration | Success Criteria |
|-------|------------|----------|------------------|
| 1 | 5% | 24 hours | Error rate < 0.1%, P95 < 200ms |
| 2 | 10% | 24 hours | Error rate < 0.1%, P95 < 200ms |
| 3 | 25% | 24 hours | Error rate < 0.1%, P95 < 200ms |
| 4 | 50% | 48 hours | Error rate < 0.1%, P95 < 200ms |
| 5 | 100% | 2 weeks | Error rate < 0.1%, P95 < 200ms |

**Configuration for each phase:**
```ruby
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 5  # Increase as per schedule
})
```

**Acceptance Criteria:**
- [ ] Each phase runs for specified duration
- [ ] Error rate stays below threshold
- [ ] Latency stays below threshold
- [ ] No rollbacks required

### WI-4.4: Full Migration

**Description:** Route 100% of time entry traffic to Spring Boot.

**Steps:**

1. Set rollout to 100%:
```ruby
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :spring_with_fallback,
  rollout_percentage: 100
})
```

2. Monitor for 2 weeks
3. Optionally disable fallback after stable period:
```ruby
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :spring_only
})
```

**Acceptance Criteria:**
- [ ] 100% traffic on Spring Boot for 2 weeks
- [ ] No rollbacks required
- [ ] Fallback rate < 0.1%
- [ ] All metrics within acceptable range

### WI-4.5: Rails Code Cleanup

**Description:** Remove deprecated Rails time entry code after successful migration.

**Steps:**

1. Mark Rails time entry code as deprecated
2. Wait 4 weeks after full migration
3. Remove Rails time entry implementation
4. Keep facade for backward compatibility

**Files to Remove (after migration stable):**
- `app/controllers/timelog_controller.rb` (API actions only)
- `app/models/time_entry.rb` (keep for read-only access if needed)
- `app/views/timelog/` (API views only)

**Acceptance Criteria:**
- [ ] 4 weeks stable on Spring Boot
- [ ] Rails code marked deprecated
- [ ] Removal plan approved
- [ ] Tests updated

## Adding New Migrated Components

### Step-by-Step Guide

When migrating a new bounded context (e.g., Issues, Wiki):

#### 1. Create Spring Boot Implementation

Follow patterns from Phase 2 (`2/PHASE2_HANDOFF.md`):
- Create entity, repository, service, controller
- Implement API endpoints matching Rails format
- Add tests and documentation

#### 2. Create Facade in Rails

```ruby
# 3/INTEGRATION_FACADE/issue_facade.rb
module Integration
  class IssueFacade
    include Singleton
    
    def initialize
      @routing_service = RoutingDecisionService.instance
      @spring_client = SpringBootClient.instance
    end
    
    def list(params:, user:, project: nil)
      context = build_context(user: user, project: project)
      decision = @routing_service.decide('issues', context: context)
      
      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_list_issues(params, user, decision.correlation_id)
        when :rails
          FacadeResult.new(success: true, data: { delegate_to_controller: true }, source: :rails)
        end
      end
    end
    
    # ... implement other methods ...
  end
end
```

#### 3. Add Feature Flag

Update `feature_flag_service.rb`:

```ruby
def load_default_flags
  @flags = {
    # ... existing flags ...
    
    routing_issues: {
      enabled: false,
      strategy: :rails_only,
      rollout_percentage: 0,
      enabled_tenants: [],
      enabled_users: [],
      description: 'Route issue requests to Spring Boot'
    }
  }
end
```

#### 4. Create Controller Concern

```ruby
# 3/INTEGRATION_FACADE/issues_controller_concern.rb
module Integration
  module IssuesControllerConcern
    extend ActiveSupport::Concern
    
    included do
      around_action :with_facade_routing, only: [:index, :show, :create, :update, :destroy]
    end
    
    private
    
    def with_facade_routing
      return yield unless spring_boot_integration_enabled?
      
      facade = IssueFacade.instance
      # ... implement routing logic ...
    end
  end
end
```

#### 5. Include in Controller

```ruby
class IssuesController < ApplicationController
  include Integration::IssuesControllerConcern if defined?(Integration::IssuesControllerConcern)
end
```

#### 6. Follow Migration Process

1. Enable shadow mode
2. Validate responses match
3. Canary rollout
4. Full migration

## Monitoring and Alerting

### Key Dashboards

1. **Routing Overview**
   - Requests by target (Rails vs Spring Boot)
   - Fallback rate
   - Circuit breaker state

2. **Spring Boot Health**
   - Request latency (P50, P95, P99)
   - Error rate
   - Throughput

3. **Migration Progress**
   - Rollout percentage over time
   - Response match rate
   - Incidents and rollbacks

### Alert Thresholds

| Metric | Warning | Critical |
|--------|---------|----------|
| Fallback Rate | > 5% | > 10% |
| Error Rate | > 0.5% | > 1% |
| P95 Latency | > 500ms | > 1000ms |
| Circuit Breaker | - | Open |

### Log Queries

See `3/ROUTING_DECISION_LOGGING.md` for detailed log query examples.

## Rollback Procedures

### Immediate Rollback

```ruby
# Disable Spring Boot routing
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: false
})
```

### Reset All Flags

```ruby
Integration::FeatureFlagService.instance.reset_to_defaults!
```

### Reset Circuit Breaker

```ruby
Integration::SpringBootClient.instance.instance_variable_get(:@circuit_breaker).reset!
```

### Disable Integration Entirely

```bash
export ENABLE_SPRING_BOOT_INTEGRATION=false
# Restart Rails
```

## Troubleshooting

### Common Issues

#### Circuit Breaker Opens Frequently

**Symptoms:** Requests falling back to Rails, circuit breaker state changes in logs

**Causes:**
- Spring Boot service unhealthy
- Network issues
- Timeout too short

**Resolution:**
1. Check Spring Boot health: `curl http://spring-boot:8080/actuator/health`
2. Review Spring Boot logs for errors
3. Increase timeout if needed
4. Reset circuit breaker after fixing

#### Response Mismatches in Shadow Mode

**Symptoms:** `response_mismatch` events in logs

**Causes:**
- Different date/time formatting
- Different field ordering
- Missing fields in Spring Boot response

**Resolution:**
1. Review mismatch details in logs
2. Update Spring Boot response format
3. Update ResponseComparator if difference is acceptable

#### High Latency

**Symptoms:** P95 latency exceeds threshold

**Causes:**
- Database queries slow
- Network latency
- Spring Boot under-provisioned

**Resolution:**
1. Review Spring Boot metrics
2. Check database query performance
3. Scale Spring Boot if needed

## Related Documents

| Document | Description |
|----------|-------------|
| `0/PHASE0_HANDOFF.md` | Migration planning and first slice selection |
| `1/PHASE1_HANDOFF.md` | Time Tracking specifications |
| `2/PHASE2_HANDOFF.md` | Spring Boot landing zone guide |
| `3/RAILS_SEAMS.md` | Seam architecture and usage |
| `3/FEATURE_FLAGS.md` | Feature flag configuration |
| `3/ROUTING_DECISION_LOGGING.md` | Observability guide |

## Success Criteria for Phase 4

- [ ] Integration layer deployed to production
- [ ] Shadow mode validated with < 1% mismatch rate
- [ ] Canary rollout completed without rollbacks
- [ ] 100% traffic on Spring Boot for 2 weeks
- [ ] All metrics within acceptable thresholds
- [ ] Documentation updated
- [ ] Rails code cleanup plan approved

## Contact and Support

For questions about the integration layer:
1. Review documentation in `3/` directory
2. Check logs for detailed error information
3. Use correlation IDs to trace request flow
4. Consult Phase 0-2 artifacts for context
