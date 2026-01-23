# Phase 3: Rails Seams Documentation

This document describes the seams introduced in the Rails application to enable strangler-style incremental migration to Spring Boot.

## Overview

Seams are well-defined integration points that allow routing decisions between Rails and Spring Boot without scattering conditional logic throughout the codebase. The seam architecture follows the Anti-Corruption Layer pattern, providing a clean boundary between the legacy Rails system and the new Spring Boot service.

## Architecture

```
┌─────────────────────────────────────────────────────────────────────────┐
│                           Rails Application                              │
├─────────────────────────────────────────────────────────────────────────┤
│                                                                          │
│  ┌──────────────────┐    ┌──────────────────────────────────────────┐  │
│  │ TimelogController │───▶│ TimelogControllerConcern                 │  │
│  └──────────────────┘    │ - Intercepts API requests                 │  │
│                          │ - Delegates to facade                     │  │
│                          └──────────────────────────────────────────┘  │
│                                         │                               │
│                                         ▼                               │
│  ┌──────────────────────────────────────────────────────────────────┐  │
│  │                    Integration Facade Layer                       │  │
│  ├──────────────────────────────────────────────────────────────────┤  │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐   │  │
│  │  │ TimeEntryFacade │  │RoutingDecision  │  │FeatureFlagService│  │  │
│  │  │                 │  │Service          │  │                  │  │  │
│  │  │ - list()        │  │                 │  │ - enabled?()     │  │  │
│  │  │ - show()        │  │ - decide()      │  │ - routing_       │  │  │
│  │  │ - create()      │  │                 │  │   strategy()     │  │  │
│  │  │ - update()      │  │                 │  │                  │  │  │
│  │  │ - destroy()     │  │                 │  │                  │  │  │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘   │  │
│  │           │                    │                    │             │  │
│  │           ▼                    ▼                    ▼             │  │
│  │  ┌─────────────────┐  ┌─────────────────┐  ┌─────────────────┐   │  │
│  │  │SpringBootClient │  │ CircuitBreaker  │  │ResponseComparator│  │  │
│  │  │                 │  │                 │  │                  │  │  │
│  │  │ - get()         │  │ - call()        │  │ - compare()      │  │  │
│  │  │ - post()        │  │ - open?()       │  │                  │  │  │
│  │  │ - put()         │  │ - reset!()      │  │                  │  │  │
│  │  │ - delete()      │  │                 │  │                  │  │  │
│  │  └─────────────────┘  └─────────────────┘  └─────────────────┘   │  │
│  └──────────────────────────────────────────────────────────────────┘  │
│                                         │                               │
└─────────────────────────────────────────┼───────────────────────────────┘
                                          │
                                          ▼
                              ┌─────────────────────┐
                              │  Spring Boot Service │
                              │  (Time Tracking)     │
                              └─────────────────────┘
```

## Seam Components

### 1. TimeEntryFacade

**Location:** `3/INTEGRATION_FACADE/time_entry_facade.rb`

**Purpose:** Single entry point for all time entry operations. Encapsulates routing logic and provides a consistent interface regardless of which backend handles the request.

**Interface:**

```ruby
facade = Integration::TimeEntryFacade.instance

# List time entries
result = facade.list(params: { project_id: 1 }, user: current_user, project: @project)

# Show single time entry
result = facade.show(id: 123, user: current_user)

# Create time entry
result = facade.create(
  attributes: { hours: 2.5, activity_id: 9, spent_on: Date.today },
  user: current_user,
  project: @project,
  issue: @issue
)

# Update time entry
result = facade.update(id: 123, attributes: { hours: 3.0 }, user: current_user)

# Destroy time entry
result = facade.destroy(id: 123, user: current_user)

# Bulk operations
result = facade.bulk_update(ids: [1, 2, 3], attributes: { activity_id: 10 }, user: current_user)
result = facade.bulk_destroy(ids: [1, 2, 3], user: current_user)
```

**Result Object:**

```ruby
result.success?              # true/false
result.failure?              # true/false
result.data                  # Response data (Hash or nil)
result.errors                # Array of error messages
result.source                # :rails or :spring
result.status_code           # HTTP status code
result.delegate_to_controller?  # true if Rails should handle normally
result.from_spring?          # true if response came from Spring Boot
result.from_rails?           # true if response came from Rails
```

### 2. RoutingDecisionService

**Location:** `3/INTEGRATION_FACADE/routing_decision_service.rb`

**Purpose:** Determines where to route each request based on feature flags, circuit breaker state, and context.

**Interface:**

```ruby
service = Integration::RoutingDecisionService.instance

decision = service.decide('time_entries', context: {
  user_id: current_user.id,
  tenant_id: 'tenant_alpha',
  project_id: 1,
  correlation_id: request_correlation_id
})

decision.outcome           # :route_to_rails, :route_to_spring, :route_to_spring_with_fallback, :shadow_mode
decision.reason            # Explanation of why this decision was made
decision.correlation_id    # Correlation ID for tracing
decision.route_to_rails?   # true if Rails should handle
decision.route_to_spring?  # true if Spring Boot should handle
decision.fallback_enabled? # true if fallback to Rails is available
decision.shadow_mode?      # true if in shadow mode
```

### 3. FeatureFlagService

**Location:** `3/INTEGRATION_FACADE/feature_flag_service.rb`

**Purpose:** Manages feature flags that control routing behavior.

**Interface:**

```ruby
service = Integration::FeatureFlagService.instance

# Check if flag is enabled
service.enabled?(:routing_time_entries, context: { user_id: 123 })

# Get routing strategy
service.routing_strategy('time_entries', context: { user_id: 123 })
# Returns: :rails_only, :spring_only, :spring_with_fallback, :shadow_mode, :percentage_rollout

# Get flag configuration
service.get_flag(:routing_time_entries)

# Set flag configuration
service.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :spring_with_fallback,
  rollout_percentage: 10,
  enabled_tenants: ['tenant_alpha'],
  enabled_users: ['123']
})

# Get all flags
service.all_flags

# Reset to defaults
service.reset_to_defaults!

# Check tenant/user specific
service.tenant_enabled?(:routing_time_entries, 'tenant_alpha')
service.user_in_rollout?(:routing_time_entries, 123)
```

### 4. SpringBootClient

**Location:** `3/INTEGRATION_FACADE/spring_boot_client.rb`

**Purpose:** HTTP client for communicating with Spring Boot service. Includes circuit breaker, timeout handling, and structured logging.

**Interface:**

```ruby
client = Integration::SpringBootClient.instance

# HTTP methods
response = client.get('/time_entries.json', params: { project_id: 1 }, headers: {}, correlation_id: 'abc123')
response = client.post('/time_entries.json', body: { time_entry: {...} }, headers: {}, correlation_id: 'abc123')
response = client.put('/time_entries/1.json', body: { time_entry: {...} }, headers: {}, correlation_id: 'abc123')
response = client.delete('/time_entries/1.json', headers: {}, correlation_id: 'abc123')

# Health check
client.healthy?  # true/false

# Circuit breaker state
client.circuit_open?  # true/false
```

**Response Format:**

```ruby
{
  status_code: 200,
  body: { time_entries: [...], total_count: 10, offset: 0, limit: 25 },
  headers: { 'content-type' => ['application/json'] }
}
```

### 5. CircuitBreaker

**Location:** `3/INTEGRATION_FACADE/circuit_breaker.rb`

**Purpose:** Prevents cascading failures by stopping requests to Spring Boot when it's unhealthy.

**Interface:**

```ruby
breaker = Integration::CircuitBreaker.new(
  failure_threshold: 5,    # Open after 5 failures
  recovery_timeout: 30,    # Try again after 30 seconds
  name: 'spring_boot'
)

# Execute with circuit breaker protection
result = breaker.call do
  # Make request to Spring Boot
end

# Check state
breaker.open?       # true if circuit is open (blocking requests)
breaker.closed?     # true if circuit is closed (allowing requests)
breaker.half_open?  # true if circuit is testing recovery

# Manual reset
breaker.reset!

# Get stats
breaker.stats
# {
#   name: 'spring_boot',
#   state: :closed,
#   failure_count: 2,
#   failure_threshold: 5,
#   recovery_timeout: 30,
#   last_failure_time: '2026-01-23T10:30:00Z',
#   time_until_recovery: nil
# }
```

### 6. CorrelationIdMiddleware

**Location:** `3/INTEGRATION_FACADE/correlation_id_middleware.rb`

**Purpose:** Ensures every request has a correlation ID for distributed tracing.

**Usage:**

```ruby
# In config/application.rb or initializer
Rails.application.config.middleware.insert_before(
  Rails::Rack::Logger,
  Integration::CorrelationIdMiddleware
)
```

**Behavior:**
- Extracts `X-Correlation-ID` header from incoming request, or generates new UUID
- Stores in `Thread.current[:correlation_id]` for access throughout request
- Adds `X-Correlation-ID` header to response
- Logs request start and completion with correlation ID

### 7. TimelogControllerConcern

**Location:** `3/INTEGRATION_FACADE/timelog_controller_concern.rb`

**Purpose:** Integrates the facade with the existing TimelogController without modifying the original controller code.

**Usage:**

```ruby
# In app/controllers/timelog_controller.rb
class TimelogController < ApplicationController
  include Integration::TimelogControllerConcern if defined?(Integration::TimelogControllerConcern)
  
  # ... existing code ...
end
```

**Behavior:**
- Intercepts API requests (format.api)
- Delegates to TimeEntryFacade
- Returns Spring Boot response if available
- Falls back to original Rails behavior if needed

## How to Use the Seams

### Step 1: Enable the Integration Layer

Create `config/initializers/integration_facade.rb`:

```ruby
# Load integration modules
if Rails.env.production? || ENV['ENABLE_SPRING_BOOT_INTEGRATION'] == 'true'
  integration_path = Rails.root.join('3', 'INTEGRATION_FACADE')
  
  require integration_path.join('circuit_breaker')
  require integration_path.join('spring_boot_client')
  require integration_path.join('feature_flag_service')
  require integration_path.join('routing_decision_service')
  require integration_path.join('response_comparator')
  require integration_path.join('time_entry_facade')
  require integration_path.join('correlation_id_middleware')
  require integration_path.join('integration_logger')
  require integration_path.join('admin_controller_concern')
  require integration_path.join('timelog_controller_concern')
  
  # Add middleware
  Rails.application.config.middleware.insert_before(
    Rails::Rack::Logger,
    Integration::CorrelationIdMiddleware
  )
end
```

### Step 2: Configure Environment Variables

```bash
# Required
export ENABLE_SPRING_BOOT_INTEGRATION=true
export SPRING_BOOT_URL=http://spring-boot-service:8080

# Optional
export SPRING_BOOT_TIMEOUT=5
export SPRING_BOOT_OPEN_TIMEOUT=2
```

### Step 3: Include Controller Concern

Modify `app/controllers/timelog_controller.rb`:

```ruby
class TimelogController < ApplicationController
  include Integration::TimelogControllerConcern if defined?(Integration::TimelogControllerConcern)
  
  # ... existing code unchanged ...
end
```

### Step 4: Enable Routing via Feature Flags

```ruby
# Start with shadow mode to validate
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :shadow_mode
})

# Enable response comparison
Integration::FeatureFlagService.instance.set_flag(:spring_boot_response_comparison, {
  enabled: true
})

# After validation, enable canary rollout
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: true,
  strategy: :percentage_rollout,
  rollout_percentage: 5
})
```

## Adding Seams for New Features

To add seams for a new feature (e.g., Issues):

### 1. Create Feature Facade

```ruby
# 3/INTEGRATION_FACADE/issue_facade.rb
module Integration
  class IssueFacade
    include Singleton
    
    def list(params:, user:, project: nil)
      context = build_context(user: user, project: project)
      decision = @routing_service.decide('issues', context: context)
      
      execute_with_routing(decision) do |target|
        case target
        when :spring
          spring_list_issues(params, user, decision.correlation_id)
        when :rails
          rails_list_issues(params, user, project)
        end
      end
    end
    
    # ... similar methods for show, create, update, destroy ...
  end
end
```

### 2. Add Feature Flag

```ruby
# In feature_flag_service.rb, add to load_default_flags
routing_issues: {
  enabled: false,
  strategy: :rails_only,
  rollout_percentage: 0,
  enabled_tenants: [],
  enabled_users: [],
  description: 'Route issue requests to Spring Boot'
}
```

### 3. Create Controller Concern

```ruby
# 3/INTEGRATION_FACADE/issues_controller_concern.rb
module Integration
  module IssuesControllerConcern
    extend ActiveSupport::Concern
    
    included do
      around_action :with_facade_routing, only: [:index, :show, :create, :update, :destroy]
    end
    
    # ... similar to TimelogControllerConcern ...
  end
end
```

### 4. Include in Controller

```ruby
class IssuesController < ApplicationController
  include Integration::IssuesControllerConcern if defined?(Integration::IssuesControllerConcern)
end
```

## Rollback Procedures

### Immediate Rollback

```ruby
# Disable all Spring Boot routing
Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
  enabled: false
})

# Or reset all flags
Integration::FeatureFlagService.instance.reset_to_defaults!
```

### Reset Circuit Breaker

```ruby
Integration::SpringBootClient.instance.instance_variable_get(:@circuit_breaker).reset!
```

### Disable Integration Entirely

```bash
# Set environment variable
export ENABLE_SPRING_BOOT_INTEGRATION=false

# Restart Rails
```

## Testing the Seams

### Unit Testing Facade

```ruby
require 'test_helper'

class TimeEntryFacadeTest < ActiveSupport::TestCase
  setup do
    @facade = Integration::TimeEntryFacade.instance
    @user = users(:admin)
  end
  
  test "list delegates to rails when routing disabled" do
    Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, { enabled: false })
    
    result = @facade.list(params: {}, user: @user)
    
    assert result.delegate_to_controller?
    assert result.from_rails?
  end
  
  test "list routes to spring when enabled" do
    Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
      enabled: true,
      strategy: :spring_with_fallback
    })
    
    # Mock Spring Boot response
    mock_response = { status_code: 200, body: { time_entries: [] } }
    Integration::SpringBootClient.instance.stub(:get, mock_response) do
      result = @facade.list(params: {}, user: @user)
      
      assert result.success?
      assert result.from_spring?
    end
  end
end
```

### Integration Testing

```ruby
require 'test_helper'

class TimeEntriesApiTest < ActionDispatch::IntegrationTest
  setup do
    @user = users(:admin)
    @api_key = @user.api_key
  end
  
  test "GET /time_entries.json with spring boot routing" do
    Integration::FeatureFlagService.instance.set_flag(:routing_time_entries, {
      enabled: true,
      strategy: :spring_with_fallback
    })
    
    get '/time_entries.json', headers: { 'X-Redmine-API-Key' => @api_key }
    
    assert_response :success
    assert_includes response.headers, 'X-Correlation-ID'
  end
end
```

## Monitoring Seam Health

### Key Metrics

1. **Routing Distribution**: Percentage of requests to Rails vs Spring Boot
2. **Fallback Rate**: How often Spring Boot requests fall back to Rails
3. **Circuit Breaker State**: Current state and state change frequency
4. **Response Match Rate**: In shadow mode, how often responses match

### Log Events to Monitor

```
event: routing_decision
event: facade_fallback_triggered
event: circuit_breaker_state_change
event: response_mismatch
```

See `3/ROUTING_DECISION_LOGGING.md` for detailed logging documentation.
