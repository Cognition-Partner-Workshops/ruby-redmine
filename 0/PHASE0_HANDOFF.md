# Phase 0: Handoff Document

## Overview

This document provides work items and guidance for Phase 1 (Infrastructure & Foundation) and Phase 2 (First Slice Implementation) agents. It summarizes key decisions from Phase 0 and defines the scope of work for subsequent phases.

## 1. Phase 0 Summary

### 1.1 Key Artifacts Produced

| Document | Purpose |
|----------|---------|
| INVENTORY.md | Complete system inventory of Rails Redmine |
| BOUNDED_CONTEXTS.md | Domain decomposition and dependency mapping |
| SUCCESS_CRITERIA.md | Acceptance gates and requirements |
| FIRST_SLICE.md | Time Tracking as recommended first slice |

### 1.2 Key Decisions

| Decision | Rationale |
|----------|-----------|
| First Slice: Time Tracking | Lowest coupling, clear boundaries, high value |
| Migration Pattern: Strangler Fig | Gradual migration with shared database |
| Target Framework: Spring Boot | Industry standard, team familiarity assumed |
| Database: Shared during migration | Minimizes data sync complexity |

### 1.3 Identified Risks

| Risk | Mitigation Assigned To |
|------|------------------------|
| Permission model complexity | Phase 1 |
| API response format parity | Phase 2 |
| Date/timezone handling | Phase 2 |
| Performance regression | Phase 2 |

## 2. Phase 1: Infrastructure & Foundation

### 2.1 Objective

Establish the Spring Boot project structure, CI/CD pipeline, shared authentication mechanism, and foundational services required by all subsequent slices.

### 2.2 Work Items

#### WI-1.1: Project Scaffolding

**Description:** Create the Spring Boot project with standard structure and dependencies.

**Acceptance Criteria:**
- [ ] Spring Boot 3.x project created with Gradle or Maven
- [ ] Package structure follows domain-driven design
- [ ] Standard dependencies configured (see FIRST_SLICE.md)
- [ ] Application properties externalized
- [ ] Docker support for local development
- [ ] README with setup instructions

**Estimated Effort:** 2-3 days

#### WI-1.2: Database Configuration

**Description:** Configure database connectivity to shared Redmine database.

**Acceptance Criteria:**
- [ ] PostgreSQL/MySQL connection configured
- [ ] Connection pooling (HikariCP) configured
- [ ] Read-only and read-write datasources (if needed)
- [ ] Flyway configured (no migrations yet, just setup)
- [ ] Database health check endpoint

**Estimated Effort:** 1-2 days

**Notes:**
- Use same database as Rails Redmine
- Connection string from environment variables
- Pool size: start with 10, tune based on load

#### WI-1.3: Authentication Integration

**Description:** Implement authentication that works with existing Redmine sessions/tokens.

**Acceptance Criteria:**
- [ ] API key authentication (X-Redmine-API-Key header)
- [ ] HTTP Basic authentication (username/password)
- [ ] Session token validation (shared with Rails)
- [ ] OAuth2 token validation (Doorkeeper tokens)
- [ ] User context available in all requests
- [ ] Anonymous user handling

**Estimated Effort:** 3-5 days

**Implementation Notes:**
```java
// Authentication flow
1. Check X-Redmine-API-Key header -> lookup in users table
2. Check Authorization: Basic -> validate against users table
3. Check session cookie -> validate against tokens table
4. Check OAuth Bearer token -> validate against oauth_access_tokens
5. Fall back to anonymous user
```

**Database Queries:**
```sql
-- API Key lookup
SELECT * FROM users WHERE id = (
  SELECT user_id FROM tokens 
  WHERE value = ? AND action = 'api'
);

-- Session token validation
SELECT * FROM tokens 
WHERE user_id = ? AND value = ? AND action = 'session'
  AND (updated_on > NOW() - INTERVAL '30 days');
```

#### WI-1.4: Authorization Framework

**Description:** Implement permission checking compatible with Redmine's RBAC model.

**Acceptance Criteria:**
- [ ] Permission evaluation service
- [ ] Project membership lookup
- [ ] Role permission lookup
- [ ] Global vs project-scoped permissions
- [ ] Built-in roles (Anonymous, Non-member) handling
- [ ] Method security annotations working

**Estimated Effort:** 3-5 days

**Implementation Notes:**
```java
// Permission check pseudocode
boolean allowed_to(User user, String permission, Project project) {
    if (user.isAdmin()) return true;
    
    if (project == null) {
        // Global permission check
        return user.hasGlobalPermission(permission);
    }
    
    Member member = findMember(user, project);
    if (member == null) {
        // Check non-member role
        Role nonMember = Role.findBuiltin(BUILTIN_NON_MEMBER);
        return nonMember.hasPermission(permission);
    }
    
    return member.getRoles().stream()
        .anyMatch(role -> role.hasPermission(permission));
}
```

**Key Tables:**
- users (id, admin, status)
- members (user_id, project_id)
- member_roles (member_id, role_id)
- roles (id, permissions - serialized array)

#### WI-1.5: CI/CD Pipeline

**Description:** Set up continuous integration and deployment pipeline.

**Acceptance Criteria:**
- [ ] Build on every push
- [ ] Unit tests run automatically
- [ ] Integration tests run automatically
- [ ] Code coverage reporting
- [ ] Static analysis (SonarQube or similar)
- [ ] Docker image build
- [ ] Deployment to staging environment

**Estimated Effort:** 2-3 days

#### WI-1.6: Observability Setup

**Description:** Configure logging, metrics, and health checks.

**Acceptance Criteria:**
- [ ] Structured JSON logging (Logback)
- [ ] Micrometer metrics with Prometheus endpoint
- [ ] Spring Actuator health checks
- [ ] Request tracing (correlation IDs)
- [ ] Database connection pool metrics

**Estimated Effort:** 1-2 days

#### WI-1.7: API Response Framework

**Description:** Create response formatting that matches Redmine API format.

**Acceptance Criteria:**
- [ ] JSON response wrapper matching Redmine format
- [ ] XML response support (optional, lower priority)
- [ ] Error response format matching Redmine
- [ ] Pagination format matching Redmine
- [ ] Date/time formatting matching Redmine

**Estimated Effort:** 2-3 days

**Response Format Examples:**
```json
// Success response
{
  "time_entry": {
    "id": 123,
    "project": {"id": 1, "name": "Project"},
    ...
  }
}

// List response
{
  "time_entries": [...],
  "total_count": 100,
  "offset": 0,
  "limit": 25
}

// Error response
{
  "errors": ["Hours cannot be blank", "Activity is invalid"]
}
```

### 2.3 Phase 1 Deliverables

| Deliverable | Description |
|-------------|-------------|
| Spring Boot Project | Fully configured, buildable project |
| Authentication Service | Working auth with all Redmine methods |
| Authorization Service | Permission checking service |
| CI/CD Pipeline | Automated build and deploy |
| Documentation | Setup guide, architecture decisions |

### 2.4 Phase 1 Dependencies

| Dependency | Source |
|------------|--------|
| Database credentials | Operations team |
| CI/CD platform access | DevOps team |
| Staging environment | Infrastructure team |

### 2.5 Phase 1 Exit Criteria

- [ ] Project builds successfully
- [ ] All authentication methods working
- [ ] Permission checks return correct results
- [ ] CI pipeline green
- [ ] Staging deployment successful
- [ ] Health check endpoints responding

## 3. Phase 2: Time Tracking Slice

### 3.1 Objective

Implement the Time Tracking bounded context as the first migrated slice, achieving full API parity with Rails Redmine.

### 3.2 Prerequisites from Phase 1

- Working authentication service
- Working authorization service
- Database connectivity
- CI/CD pipeline
- Response formatting framework

### 3.3 Work Items

#### WI-2.1: TimeEntry Entity and Repository

**Description:** Create JPA entity and repository for time_entries table.

**Acceptance Criteria:**
- [ ] TimeEntry entity maps to time_entries table
- [ ] All columns mapped correctly
- [ ] Repository with standard CRUD operations
- [ ] Custom queries for filtering
- [ ] Pagination support

**Estimated Effort:** 2-3 days

**Entity Definition:**
```java
@Entity
@Table(name = "time_entries")
public class TimeEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "project_id", nullable = false)
    private Long projectId;
    
    @Column(name = "issue_id")
    private Long issueId;
    
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    @Column(name = "activity_id", nullable = false)
    private Long activityId;
    
    @Column(name = "author_id")
    private Long authorId;
    
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal hours;
    
    @Column(length = 1024)
    private String comments;
    
    @Column(name = "spent_on", nullable = false)
    private LocalDate spentOn;
    
    @Column(name = "tyear", nullable = false)
    private Integer tyear;
    
    @Column(name = "tmonth", nullable = false)
    private Integer tmonth;
    
    @Column(name = "tweek", nullable = false)
    private Integer tweek;
    
    @Column(name = "created_on", nullable = false)
    private Instant createdOn;
    
    @Column(name = "updated_on", nullable = false)
    private Instant updatedOn;
    
    // Getters, setters, equals, hashCode
}
```

#### WI-2.2: TimeEntry Service Layer

**Description:** Implement business logic for time entry operations.

**Acceptance Criteria:**
- [ ] Create time entry with validation
- [ ] Update time entry with validation
- [ ] Delete time entry
- [ ] Bulk update operations
- [ ] Permission checks integrated
- [ ] Denormalized fields (tyear, tmonth, tweek) calculated

**Estimated Effort:** 3-4 days

**Validation Rules:**
```java
public class TimeEntryValidator {
    public void validate(TimeEntry entry, User user) {
        // Required fields
        requireNotNull(entry.getProjectId(), "Project");
        requireNotNull(entry.getActivityId(), "Activity");
        requireNotNull(entry.getSpentOn(), "Date");
        requireNotNull(entry.getHours(), "Hours");
        
        // Hours validation
        if (!settings.isTimelogAccept0Hours() && 
            entry.getHours().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ValidationException("Hours must be greater than 0");
        }
        
        if (entry.getHours().compareTo(new BigDecimal("999")) > 0) {
            throw new ValidationException("Hours cannot exceed 999");
        }
        
        // Date validation
        if (!settings.isTimelogAcceptFutureDates() && 
            entry.getSpentOn().isAfter(LocalDate.now())) {
            throw new ValidationException("Date cannot be in the future");
        }
        
        // Project validation
        Project project = projectRepository.findById(entry.getProjectId())
            .orElseThrow(() -> new ValidationException("Project not found"));
        
        if (!project.isActive()) {
            throw new ValidationException("Project is not active");
        }
        
        // Permission check
        if (!permissionService.allowed(user, "log_time", project)) {
            throw new UnauthorizedException("No permission to log time");
        }
        
        // Issue validation (if provided)
        if (entry.getIssueId() != null) {
            Issue issue = issueRepository.findById(entry.getIssueId())
                .orElseThrow(() -> new ValidationException("Issue not found"));
            
            if (!issue.getProjectId().equals(entry.getProjectId())) {
                throw new ValidationException("Issue does not belong to project");
            }
        }
        
        // Activity validation
        if (!activityRepository.existsById(entry.getActivityId())) {
            throw new ValidationException("Activity not found");
        }
    }
}
```

#### WI-2.3: TimeEntry REST Controller

**Description:** Implement REST API endpoints matching Redmine API.

**Acceptance Criteria:**
- [ ] GET /time_entries - List with filtering
- [ ] GET /time_entries/:id - Show single entry
- [ ] POST /time_entries - Create entry
- [ ] PUT /time_entries/:id - Update entry
- [ ] DELETE /time_entries/:id - Delete entry
- [ ] Project-scoped endpoints
- [ ] Issue-scoped endpoints
- [ ] Response format matches Redmine exactly

**Estimated Effort:** 3-4 days

**Controller Skeleton:**
```java
@RestController
@RequestMapping("/time_entries")
public class TimeEntryController {
    
    @GetMapping
    public ResponseEntity<TimeEntriesResponse> index(
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Long issueId,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "25") int limit,
            @RequestParam(defaultValue = "0") int offset,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<TimeEntryResponse> show(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @PostMapping
    public ResponseEntity<TimeEntryResponse> create(
            @RequestBody TimeEntryRequest request,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @PutMapping("/{id}")
    public ResponseEntity<TimeEntryResponse> update(
            @PathVariable Long id,
            @RequestBody TimeEntryRequest request,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> destroy(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
}
```

#### WI-2.4: Time Report Service

**Description:** Implement time report generation with grouping and aggregation.

**Acceptance Criteria:**
- [ ] Report endpoint matching Redmine
- [ ] Grouping by project, user, issue, activity, version, category
- [ ] Time period columns (year, month, week, day)
- [ ] Filtering same as list endpoint
- [ ] Totals calculation

**Estimated Effort:** 3-4 days

**Report Query Example:**
```sql
SELECT 
    project_id,
    user_id,
    activity_id,
    tyear,
    tmonth,
    SUM(hours) as total_hours
FROM time_entries
WHERE project_id = ?
  AND spent_on BETWEEN ? AND ?
GROUP BY project_id, user_id, activity_id, tyear, tmonth
ORDER BY tyear, tmonth;
```

#### WI-2.5: Bulk Operations

**Description:** Implement bulk edit and bulk delete for time entries.

**Acceptance Criteria:**
- [ ] GET /time_entries/bulk_edit - Bulk edit form data
- [ ] POST /time_entries/bulk_update - Apply bulk changes
- [ ] DELETE /time_entries/destroy - Bulk delete
- [ ] Permission checks for each entry
- [ ] Partial success handling

**Estimated Effort:** 2-3 days

#### WI-2.6: CSV Export

**Description:** Implement CSV export for time entries.

**Acceptance Criteria:**
- [ ] Export matching Redmine CSV format
- [ ] All columns included
- [ ] Proper encoding (UTF-8 with BOM)
- [ ] Date formatting matches Redmine

**Estimated Effort:** 1-2 days

#### WI-2.7: Integration Testing

**Description:** Comprehensive integration tests for all endpoints.

**Acceptance Criteria:**
- [ ] Tests for all CRUD operations
- [ ] Tests for all filter combinations
- [ ] Tests for permission scenarios
- [ ] Tests for validation errors
- [ ] Tests for edge cases
- [ ] Response format validation

**Estimated Effort:** 3-4 days

#### WI-2.8: Contract Testing

**Description:** Verify API responses match Rails Redmine exactly.

**Acceptance Criteria:**
- [ ] Capture sample responses from Rails
- [ ] Compare Spring Boot responses field by field
- [ ] Document any intentional differences
- [ ] Automated comparison in CI

**Estimated Effort:** 2-3 days

#### WI-2.9: Shadow Mode Deployment

**Description:** Deploy alongside Rails with traffic mirroring.

**Acceptance Criteria:**
- [ ] Deploy to production environment
- [ ] Configure traffic mirroring
- [ ] Log response differences
- [ ] Monitor error rates
- [ ] No user-facing impact

**Estimated Effort:** 2-3 days

#### WI-2.10: Canary Release

**Description:** Gradually shift traffic to Spring Boot.

**Acceptance Criteria:**
- [ ] 5% traffic shift, monitor 24h
- [ ] 25% traffic shift, monitor 24h
- [ ] 50% traffic shift, monitor 24h
- [ ] 100% traffic shift
- [ ] Rollback procedure tested

**Estimated Effort:** 1-2 weeks (calendar time)

### 3.4 Phase 2 Deliverables

| Deliverable | Description |
|-------------|-------------|
| TimeEntry Service | Complete CRUD + reports |
| API Endpoints | All time entry endpoints |
| Test Suite | Unit + integration + contract tests |
| Documentation | API documentation, runbook |
| Deployment | Production deployment with traffic routing |

### 3.5 Phase 2 Exit Criteria

- [ ] All endpoints implemented and tested
- [ ] API parity verified with contract tests
- [ ] Performance meets requirements (see SUCCESS_CRITERIA.md)
- [ ] 100% traffic migrated to Spring Boot
- [ ] No rollback required for 2 weeks
- [ ] Monitoring and alerting in place

## 4. Reference Information

### 4.1 Key Files in Rails Codebase

| File | Purpose |
|------|---------|
| app/controllers/timelog_controller.rb | Time entry controller |
| app/models/time_entry.rb | Time entry model |
| app/models/time_entry_query.rb | Query/filter logic |
| app/helpers/timelog_helper.rb | View helpers |
| app/views/timelog/ | View templates |
| test/functional/timelog_controller_test.rb | Controller tests |
| test/unit/time_entry_test.rb | Model tests |

### 4.2 Database Schema Reference

```sql
-- time_entries table
CREATE TABLE time_entries (
  id              BIGSERIAL PRIMARY KEY,
  project_id      BIGINT NOT NULL REFERENCES projects(id),
  issue_id        BIGINT REFERENCES issues(id),
  user_id         BIGINT NOT NULL REFERENCES users(id),
  activity_id     BIGINT NOT NULL REFERENCES enumerations(id),
  hours           FLOAT NOT NULL,
  comments        VARCHAR(1024),
  spent_on        DATE NOT NULL,
  tyear           INT NOT NULL,
  tmonth          INT NOT NULL,
  tweek           INT NOT NULL,
  created_on      TIMESTAMP NOT NULL,
  updated_on      TIMESTAMP NOT NULL,
  author_id       BIGINT REFERENCES users(id)
);

CREATE INDEX time_entries_project_id ON time_entries(project_id);
CREATE INDEX time_entries_issue_id ON time_entries(issue_id);
CREATE INDEX index_time_entries_on_user_id ON time_entries(user_id);
CREATE INDEX index_time_entries_on_activity_id ON time_entries(activity_id);
CREATE INDEX index_time_entries_on_created_on ON time_entries(created_on);
```

### 4.3 API Endpoint Reference

| Method | Path | Rails Action |
|--------|------|--------------|
| GET | /time_entries | timelog#index |
| GET | /time_entries/:id | timelog#show |
| POST | /time_entries | timelog#create |
| PUT | /time_entries/:id | timelog#update |
| DELETE | /time_entries/:id | timelog#destroy |
| GET | /time_entries/report | timelog#report |
| GET | /time_entries/bulk_edit | timelog#bulk_edit |
| POST | /time_entries/bulk_update | timelog#bulk_update |
| DELETE | /time_entries/destroy | timelog#destroy (bulk) |

### 4.4 Permission Reference

| Permission | Description |
|------------|-------------|
| :view_time_entries | View time entries |
| :log_time | Create time entries |
| :edit_time_entries | Edit/delete time entries |
| :edit_own_time_entries | Edit/delete own entries only |
| :manage_project_activities | Manage project activities |

### 4.5 Settings Reference

| Setting | Default | Description |
|---------|---------|-------------|
| timelog_required_fields | [] | Required fields for time entries |
| timelog_accept_0_hours | 1 | Allow 0 hour entries |
| timelog_max_hours_per_day | 999 | Maximum hours per day |
| timelog_accept_future_dates | 1 | Allow future dates |
| timelog_accept_closed_issues | 1 | Allow time on closed issues |

## 5. Communication Channels

### 5.1 Escalation Path

| Issue Type | Contact |
|------------|---------|
| Technical blockers | Phase 0 lead |
| Infrastructure issues | DevOps team |
| Database access | DBA team |
| Business requirements | Product owner |

### 5.2 Handoff Meetings

| Meeting | Attendees | Purpose |
|---------|-----------|---------|
| Phase 0 -> Phase 1 | Phase 0 lead, Phase 1 lead | Knowledge transfer |
| Phase 1 -> Phase 2 | Phase 1 lead, Phase 2 lead | Foundation handoff |
| Weekly sync | All phase leads | Progress and blockers |

## 6. Appendix: Quick Reference

### 6.1 Technology Stack

| Component | Technology |
|-----------|------------|
| Language | Java 17+ |
| Framework | Spring Boot 3.x |
| Build | Gradle or Maven |
| Database | PostgreSQL (primary) |
| ORM | Spring Data JPA |
| Security | Spring Security |
| Testing | JUnit 5, Mockito, TestContainers |
| CI/CD | GitHub Actions / Jenkins |

### 6.2 Useful Commands

```bash
# Rails - run time entry tests
cd ~/repos/ruby-redmine
bundle exec rake test TEST=test/functional/timelog_controller_test.rb
bundle exec rake test TEST=test/unit/time_entry_test.rb

# Rails - console for exploration
bundle exec rails console

# Rails - check API response
curl -H "X-Redmine-API-Key: YOUR_KEY" http://localhost:3000/time_entries.json

# Spring Boot - run tests
./gradlew test

# Spring Boot - run application
./gradlew bootRun
```

### 6.3 Glossary

| Term | Definition |
|------|------------|
| Strangler Fig | Migration pattern where new system gradually replaces old |
| Bounded Context | Domain-driven design term for a self-contained subsystem |
| Seam | Natural boundary in code suitable for extraction |
| Shadow Mode | Running new system in parallel without serving traffic |
| Canary Release | Gradual traffic shift to new system |
