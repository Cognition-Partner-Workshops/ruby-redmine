# Phase 0: First Vertical Slice Recommendation

## Executive Summary

This document recommends **Time Tracking** as the first vertical slice for the strangler fig migration from Rails to Spring Boot. Time Tracking offers the best combination of bounded scope, low coupling, clear API surface, and meaningful business value.

## 1. Recommended First Slice: Time Tracking

### 1.1 Rationale

Time Tracking is recommended as the first migration slice for the following reasons:

**Low Coupling**
- Self-contained domain with minimal dependencies
- Only requires: Project (read), User (read), Issue (optional read)
- No other contexts depend on Time Tracking
- Clean data model with single primary table

**Clear API Surface**
- Well-defined REST endpoints
- Standard CRUD operations
- Report generation is self-contained
- Existing API documentation available

**Bounded Complexity**
- Single aggregate root (TimeEntry)
- Simple validation rules
- No complex state machines
- No nested hierarchies

**High Business Value**
- Frequently used feature
- Clear success metrics (time logged, reports generated)
- Immediate user feedback possible
- Billing/reporting use cases

**Low Risk**
- Failure does not impact core issue tracking
- Easy to route traffic between systems
- Simple rollback if needed
- Data migration is straightforward

### 1.2 Scope Definition

#### In Scope

**Entities**
- TimeEntry (primary aggregate)
- TimeEntryActivity (enumeration, read-only reference)

**Operations**
- Create time entry
- Read time entry (single and list)
- Update time entry
- Delete time entry
- Bulk edit time entries
- Bulk delete time entries
- Time report generation
- CSV export
- CSV import

**API Endpoints**
```
GET    /time_entries                    # List time entries
POST   /time_entries                    # Create time entry
GET    /time_entries/:id                # Show time entry
PUT    /time_entries/:id                # Update time entry
DELETE /time_entries/:id                # Delete time entry
GET    /time_entries/report             # Time report
GET    /time_entries/bulk_edit          # Bulk edit form
POST   /time_entries/bulk_update        # Bulk update
DELETE /time_entries/destroy            # Bulk delete

# Project-scoped
GET    /projects/:project_id/time_entries
POST   /projects/:project_id/time_entries
GET    /projects/:project_id/time_entries/report

# Issue-scoped
POST   /issues/:issue_id/time_entries
```

**Views (if migrating UI)**
- Time entry list with filtering
- Time entry form (new/edit)
- Time report with grouping
- Bulk edit form
- Context menu

#### Out of Scope (First Slice)

- TimeEntryActivity management (admin function)
- Custom fields for time entries (defer to later phase)
- Time entry import wizard (defer to later phase)
- Project/Issue creation (read-only references)

### 1.3 Database Tables

**Primary Table: time_entries**
```sql
CREATE TABLE time_entries (
  id              BIGINT PRIMARY KEY,
  project_id      BIGINT NOT NULL,      -- FK to projects
  issue_id        BIGINT,               -- FK to issues (optional)
  user_id         BIGINT NOT NULL,      -- FK to users
  activity_id     BIGINT NOT NULL,      -- FK to enumerations
  hours           FLOAT NOT NULL,
  comments        VARCHAR(1024),
  spent_on        DATE NOT NULL,
  tyear           INT NOT NULL,         -- Denormalized year
  tmonth          INT NOT NULL,         -- Denormalized month
  tweek           INT NOT NULL,         -- Denormalized week
  created_on      TIMESTAMP NOT NULL,
  updated_on      TIMESTAMP NOT NULL,
  author_id       BIGINT                -- FK to users (who created)
);
```

**Reference Table: enumerations (filtered)**
```sql
-- Read-only reference for activities
SELECT * FROM enumerations WHERE type = 'TimeEntryActivity';
```

**Custom Values (if custom fields enabled)**
```sql
-- Read-only for first slice
SELECT * FROM custom_values 
WHERE customized_type = 'TimeEntry' AND customized_id = ?;
```

### 1.4 Required Endpoints Detail

#### List Time Entries
```
GET /time_entries
GET /projects/:project_id/time_entries

Query Parameters:
- user_id: Filter by user
- project_id: Filter by project
- issue_id: Filter by issue
- activity_id: Filter by activity
- spent_on: Filter by date (supports operators)
- from: Start date
- to: End date
- hours: Filter by hours (supports operators)
- comments: Filter by comments (contains)
- limit: Pagination limit
- offset: Pagination offset
- sort: Sort field
- order: Sort direction (asc/desc)

Response: JSON array of time entries with pagination
```

#### Create Time Entry
```
POST /time_entries
POST /projects/:project_id/time_entries
POST /issues/:issue_id/time_entries

Request Body:
{
  "time_entry": {
    "project_id": 1,
    "issue_id": 123,        // optional
    "spent_on": "2024-01-15",
    "hours": 2.5,
    "activity_id": 9,
    "comments": "Worked on feature X"
  }
}

Response: Created time entry with 201 status
```

#### Update Time Entry
```
PUT /time_entries/:id

Request Body:
{
  "time_entry": {
    "hours": 3.0,
    "comments": "Updated comment"
  }
}

Response: Updated time entry with 200 status
```

#### Delete Time Entry
```
DELETE /time_entries/:id

Response: 200 OK on success
```

#### Time Report
```
GET /time_entries/report
GET /projects/:project_id/time_entries/report

Query Parameters:
- criteria[]: Grouping criteria (project, user, issue, activity, etc.)
- columns: Time period columns (year, month, week, day)
- from: Start date
- to: End date
- (all filter parameters from list)

Response: Aggregated time data grouped by criteria
```

### 1.5 Authorization Rules

| Action | Permission Required |
|--------|---------------------|
| View own time entries | :view_time_entries |
| View all time entries | :view_time_entries + visibility setting |
| Log time | :log_time |
| Edit own time entries | :edit_time_entries (own) |
| Edit all time entries | :edit_time_entries (all) |
| Delete time entries | :edit_time_entries |

**Visibility Rules:**
- Users can always see their own time entries
- "all" visibility: can see all time entries in project
- "members_of_visible_projects" visibility: can see entries of visible project members

### 1.6 Validation Rules

```java
// TimeEntry validation
@NotNull
private Long projectId;

@NotNull
private Long userId;

@NotNull
private Long activityId;

@NotNull
@PastOrPresent(unless = "setting.timelog_accept_future_dates")
private LocalDate spentOn;

@NotNull
@DecimalMin(value = "0.0", inclusive = false, unless = "setting.timelog_accept_0_hours")
@DecimalMax(value = "999.0")
private BigDecimal hours;

@Size(max = 1024)
private String comments;

// Custom validation
- Project must exist and be active
- Issue must belong to project (if specified)
- Activity must be active
- User must have :log_time permission on project
- Required fields based on settings (timelog_required_fields)
```

### 1.7 Side Effects

| Operation | Side Effect |
|-----------|-------------|
| Create | Update issue.updated_on if issue linked |
| Update | Update issue.updated_on if issue linked |
| Delete | Update issue.updated_on if issue linked |
| Any | Trigger webhook if configured |

### 1.8 Migration Risks

| Risk | Likelihood | Impact | Mitigation |
|------|------------|--------|------------|
| Permission model mismatch | Medium | High | Comprehensive permission testing |
| Report calculation differences | Low | Medium | Validate against Rails output |
| Date/timezone handling | Medium | Medium | Explicit timezone handling |
| Custom field integration | Low | Low | Defer to later phase |

## 2. Implementation Approach

### 2.1 Strangler Fig Pattern

```
                    ┌─────────────────┐
                    │   Load Balancer │
                    │   / API Gateway │
                    └────────┬────────┘
                             │
              ┌──────────────┴──────────────┐
              │                             │
              ▼                             ▼
    ┌─────────────────┐           ┌─────────────────┐
    │  Rails Redmine  │           │  Spring Boot    │
    │  (all features) │           │  (time entries) │
    └────────┬────────┘           └────────┬────────┘
             │                             │
             └──────────────┬──────────────┘
                            │
                            ▼
                    ┌─────────────────┐
                    │    Shared       │
                    │    Database     │
                    └─────────────────┘
```

### 2.2 Routing Strategy

**Phase 1: Shadow Mode**
- Route all traffic to Rails
- Mirror time entry requests to Spring Boot
- Compare responses, log differences
- No user impact

**Phase 2: Canary Release**
- Route 5% of time entry traffic to Spring Boot
- Monitor error rates and latency
- Gradually increase to 25%, 50%, 100%

**Phase 3: Full Migration**
- Route all time entry traffic to Spring Boot
- Rails time entry code becomes dormant
- Monitor for 2 weeks before removal

### 2.3 Shared Database Considerations

Both applications will share the same database during migration:

**Schema Compatibility**
- No schema changes that break Rails
- New columns must have defaults
- No column removals until Rails code removed

**Transaction Isolation**
- Both apps use same transaction isolation level
- No long-running transactions
- Optimistic locking via lock_version (if present)

**Connection Pooling**
- Separate connection pools per application
- Monitor total connection count
- Configure appropriate pool sizes

### 2.4 API Compatibility

The Spring Boot implementation must produce identical API responses:

```json
// GET /time_entries/123.json
{
  "time_entry": {
    "id": 123,
    "project": {"id": 1, "name": "Project Name"},
    "issue": {"id": 456},
    "user": {"id": 2, "name": "John Smith"},
    "activity": {"id": 9, "name": "Development"},
    "hours": 2.5,
    "comments": "Worked on feature",
    "spent_on": "2024-01-15",
    "created_on": "2024-01-15T10:30:00Z",
    "updated_on": "2024-01-15T10:30:00Z"
  }
}
```

### 2.5 Testing Strategy

**Unit Tests**
- Service layer logic
- Validation rules
- Authorization checks
- Report calculations

**Integration Tests**
- Repository operations
- API endpoint responses
- Database transactions

**Contract Tests**
- API response format matches Rails
- Error response format matches Rails
- Pagination format matches Rails

**Comparison Tests**
- Run same requests against both systems
- Compare responses field by field
- Flag any differences

## 3. Spring Boot Implementation Outline

### 3.1 Project Structure

```
time-tracking-service/
├── src/main/java/
│   └── com/redmine/timetracking/
│       ├── TimeTrackingApplication.java
│       ├── config/
│       │   ├── SecurityConfig.java
│       │   ├── DatabaseConfig.java
│       │   └── WebConfig.java
│       ├── controller/
│       │   └── TimeEntryController.java
│       ├── service/
│       │   ├── TimeEntryService.java
│       │   └── TimeReportService.java
│       ├── repository/
│       │   └── TimeEntryRepository.java
│       ├── model/
│       │   ├── TimeEntry.java
│       │   └── TimeEntryActivity.java
│       ├── dto/
│       │   ├── TimeEntryRequest.java
│       │   ├── TimeEntryResponse.java
│       │   └── TimeReportResponse.java
│       ├── security/
│       │   ├── RedmineAuthenticationProvider.java
│       │   └── PermissionEvaluator.java
│       └── exception/
│           └── GlobalExceptionHandler.java
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/
└── src/test/
```

### 3.2 Key Dependencies

```xml
<dependencies>
    <!-- Spring Boot -->
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-data-jpa</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-security</artifactId>
    </dependency>
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-validation</artifactId>
    </dependency>
    
    <!-- Database -->
    <dependency>
        <groupId>org.postgresql</groupId>
        <artifactId>postgresql</artifactId>
    </dependency>
    
    <!-- Utilities -->
    <dependency>
        <groupId>org.mapstruct</groupId>
        <artifactId>mapstruct</artifactId>
    </dependency>
</dependencies>
```

### 3.3 Entity Mapping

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
    
    @Column(nullable = false)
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
    
    @Column(name = "author_id")
    private Long authorId;
}
```

## 4. Success Metrics for First Slice

### 4.1 Functional Metrics

| Metric | Target |
|--------|--------|
| API Parity | 100% response compatibility |
| Feature Coverage | All CRUD + reports |
| Permission Accuracy | 100% match with Rails |

### 4.2 Performance Metrics

| Metric | Target |
|--------|--------|
| List Response Time (P95) | < 200ms |
| Create Response Time (P95) | < 150ms |
| Report Generation (P95) | < 1000ms |
| Error Rate | < 0.1% |

### 4.3 Operational Metrics

| Metric | Target |
|--------|--------|
| Deployment Success | 100% |
| Rollback Time | < 5 minutes |
| Zero Downtime | Yes |

## 5. Timeline Estimate

| Phase | Duration | Activities |
|-------|----------|------------|
| Setup | 1 week | Project setup, CI/CD, database connection |
| Core CRUD | 2 weeks | Entity, repository, service, controller |
| Authorization | 1 week | Permission system integration |
| Reports | 1 week | Time report generation |
| Testing | 1 week | Unit, integration, contract tests |
| Shadow Mode | 1 week | Deploy, compare responses |
| Canary Release | 2 weeks | Gradual traffic shift |
| Full Migration | 1 week | 100% traffic, monitoring |

**Total: 10-12 weeks**

## 6. Alternative Slices Considered

### 6.1 Wiki System

**Pros:**
- Isolated content management
- Clear boundaries

**Cons:**
- Text formatting complexity (Markdown/Textile)
- Attachment integration
- Cross-references to issues
- More complex than Time Tracking

### 6.2 Document Management

**Pros:**
- Simple CRUD
- Limited scope

**Cons:**
- Attachment system coupling
- Less frequently used
- Lower business value

### 6.3 News/Forums

**Pros:**
- Communication features isolated

**Cons:**
- Notification system coupling
- Watcher integration
- Threading complexity

## 7. Conclusion

Time Tracking is the optimal first slice for the Rails to Spring Boot migration because it offers:

1. **Minimal Risk** - Isolated feature with easy rollback
2. **Clear Boundaries** - Well-defined API and data model
3. **High Value** - Frequently used, measurable success
4. **Foundation Building** - Establishes patterns for future slices

The successful migration of Time Tracking will validate the strangler fig approach and provide a template for subsequent context migrations.
