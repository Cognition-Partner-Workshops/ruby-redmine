# Phase 1: Time Tracking Handoff Document

This document provides everything needed for the Spring Boot implementation team to build a compatible Time Tracking service that can replace the Rails implementation using the Strangler Fig pattern.

## Executive Summary

The Time Tracking bounded context is the recommended first vertical slice for migration due to its low coupling with other Redmine subsystems, clear API boundaries, and well-defined business rules. This document consolidates all specifications, contracts, and implementation notes needed to build a compatible Spring Boot service.

## Deliverables Checklist

| Artifact | Location | Description |
|----------|----------|-------------|
| API Catalog | `1/API_CATALOG.md` | Complete endpoint documentation with auth and side effects |
| OpenAPI Spec | `1/openapi.yaml` | Machine-readable API contract |
| Golden Master Tests | `1/GOLDEN_TESTS/` | Executable specifications with snapshots |
| Domain Invariants | `1/INVARIANTS.md` | Business rules and validation logic |
| This Document | `1/PHASE1_HANDOFF.md` | Implementation guide and notes |

## Architecture Overview

### Current Rails Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                      Rails Application                       │
├─────────────────────────────────────────────────────────────┤
│  TimelogController                                           │
│  ├── index (GET /time_entries)                              │
│  ├── show (GET /time_entries/:id)                           │
│  ├── create (POST /time_entries)                            │
│  ├── update (PUT /time_entries/:id)                         │
│  ├── destroy (DELETE /time_entries/:id)                     │
│  ├── bulk_edit / bulk_update                                │
│  └── report                                                  │
├─────────────────────────────────────────────────────────────┤
│  TimeEntry Model                                             │
│  ├── Validations (presence, numericality, custom)           │
│  ├── Associations (project, issue, user, activity)          │
│  ├── Scopes (visible, on_issue, on_project)                 │
│  └── Callbacks (webhooks, denormalization)                  │
├─────────────────────────────────────────────────────────────┤
│  TimeEntryQuery                                              │
│  └── Filtering, sorting, grouping for reports               │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                    Shared Database                           │
│  ├── time_entries                                           │
│  ├── projects                                               │
│  ├── issues                                                 │
│  ├── users                                                  │
│  └── enumerations (activities)                              │
└─────────────────────────────────────────────────────────────┘
```

### Target Spring Boot Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                   Spring Boot Service                        │
├─────────────────────────────────────────────────────────────┤
│  TimeEntryController (REST)                                  │
│  ├── @GetMapping("/time_entries")                           │
│  ├── @GetMapping("/time_entries/{id}")                      │
│  ├── @PostMapping("/time_entries")                          │
│  ├── @PutMapping("/time_entries/{id}")                      │
│  └── @DeleteMapping("/time_entries/{id}")                   │
├─────────────────────────────────────────────────────────────┤
│  TimeEntryService                                            │
│  ├── Validation logic                                       │
│  ├── Authorization checks                                   │
│  └── Business rules                                         │
├─────────────────────────────────────────────────────────────┤
│  TimeEntryRepository (JPA)                                   │
│  └── Custom queries for visibility                          │
├─────────────────────────────────────────────────────────────┤
│  WebhookService                                              │
│  └── Event publishing                                       │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                    Shared Database                           │
│                    (Same as Rails)                           │
└─────────────────────────────────────────────────────────────┘
```

## Database Schema

### Primary Table: time_entries

```sql
CREATE TABLE time_entries (
    id BIGSERIAL PRIMARY KEY,
    project_id INTEGER NOT NULL REFERENCES projects(id),
    issue_id INTEGER REFERENCES issues(id),
    user_id INTEGER NOT NULL REFERENCES users(id),
    author_id INTEGER REFERENCES users(id),
    activity_id INTEGER NOT NULL REFERENCES enumerations(id),
    hours FLOAT NOT NULL,
    comments VARCHAR(1024),
    spent_on DATE NOT NULL,
    tyear INTEGER NOT NULL,
    tmonth INTEGER NOT NULL,
    tweek INTEGER NOT NULL,
    created_on TIMESTAMP NOT NULL,
    updated_on TIMESTAMP NOT NULL
);

CREATE INDEX index_time_entries_on_activity_id ON time_entries(activity_id);
CREATE INDEX index_time_entries_on_created_on ON time_entries(created_on);
CREATE INDEX time_entries_issue_id ON time_entries(issue_id);
CREATE INDEX time_entries_project_id ON time_entries(project_id);
CREATE INDEX index_time_entries_on_user_id ON time_entries(user_id);
```

### Related Tables (Read-Only from Time Tracking perspective)

The Spring Boot service will need read access to:

- `projects` - Project information
- `issues` - Issue information
- `users` - User information
- `enumerations` - Activity types (WHERE type = 'TimeEntryActivity')
- `members` - Project membership
- `member_roles` - Role assignments
- `roles` - Permission definitions
- `settings` - Application settings

## API Endpoints Summary

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | `/time_entries.json` | API Key/Basic | List time entries |
| GET | `/time_entries/:id.json` | API Key/Basic | Get single entry |
| POST | `/time_entries.json` | API Key/Basic | Create entry |
| PUT | `/time_entries/:id.json` | API Key/Basic | Update entry |
| DELETE | `/time_entries/:id.json` | API Key/Basic | Delete entry |
| GET | `/projects/:id/time_entries.json` | API Key/Basic | List project entries |
| POST | `/projects/:id/time_entries.json` | API Key/Basic | Create in project |
| POST | `/issues/:id/time_entries.json` | API Key/Basic | Create for issue |

See `1/API_CATALOG.md` for complete documentation and `1/openapi.yaml` for the machine-readable contract.

## Authentication Implementation

### API Key Authentication

```java
@Component
public class ApiKeyAuthFilter extends OncePerRequestFilter {
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, 
                                    HttpServletResponse response, 
                                    FilterChain chain) {
        String apiKey = request.getHeader("X-Redmine-API-Key");
        if (apiKey == null) {
            apiKey = request.getParameter("key");
        }
        
        if (apiKey != null) {
            User user = userRepository.findByApiKey(apiKey);
            if (user != null && user.isActive()) {
                SecurityContextHolder.getContext()
                    .setAuthentication(new ApiKeyAuthentication(user));
            }
        }
        
        chain.doFilter(request, response);
    }
}
```

### HTTP Basic Authentication

```java
@Configuration
public class SecurityConfig {
    
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) {
        http.httpBasic(Customizer.withDefaults())
            .addFilterBefore(apiKeyAuthFilter, BasicAuthenticationFilter.class);
        return http.build();
    }
}
```

## Authorization Implementation

### Permission Checking

```java
@Service
public class AuthorizationService {
    
    public boolean canViewTimeEntries(User user, Project project) {
        return hasPermission(user, project, "view_time_entries");
    }
    
    public boolean canLogTime(User user, Project project) {
        return hasPermission(user, project, "log_time");
    }
    
    public boolean canEditTimeEntry(User user, TimeEntry entry) {
        if (hasPermission(user, entry.getProject(), "edit_time_entries")) {
            return true;
        }
        if (user.equals(entry.getUser()) && 
            hasPermission(user, entry.getProject(), "edit_own_time_entries")) {
            return true;
        }
        return false;
    }
    
    public boolean canLogTimeForOthers(User user, Project project) {
        return hasPermission(user, project, "log_time_for_other_users");
    }
}
```

### Visibility Filtering

```java
@Repository
public interface TimeEntryRepository extends JpaRepository<TimeEntry, Long> {
    
    @Query("""
        SELECT te FROM TimeEntry te
        JOIN te.project p
        JOIN Member m ON m.project = p AND m.user = :user
        JOIN m.roles r
        WHERE (r.timeEntriesVisibility = 'all' 
               OR (r.timeEntriesVisibility = 'own' AND te.user = :user)
               OR te.user = :user)
        """)
    List<TimeEntry> findVisibleByUser(@Param("user") User user, Pageable pageable);
}
```

## Validation Implementation

### Entity Validation

```java
@Entity
@Table(name = "time_entries")
public class TimeEntry {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @NotNull(message = "Project cannot be blank")
    @ManyToOne
    @JoinColumn(name = "project_id")
    private Project project;
    
    @ManyToOne
    @JoinColumn(name = "issue_id")
    private Issue issue;
    
    @NotNull(message = "User cannot be blank")
    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;
    
    @ManyToOne
    @JoinColumn(name = "author_id")
    private User author;
    
    @NotNull(message = "Activity cannot be blank")
    @ManyToOne
    @JoinColumn(name = "activity_id")
    private TimeEntryActivity activity;
    
    @NotNull(message = "Hours cannot be blank")
    @DecimalMin(value = "0.0", message = "Hours is invalid")
    private Double hours;
    
    @Size(max = 1024, message = "Comments is too long")
    private String comments;
    
    @NotNull(message = "Spent on cannot be blank")
    private LocalDate spentOn;
    
    // Denormalized fields
    private Integer tyear;
    private Integer tmonth;
    private Integer tweek;
    
    @CreationTimestamp
    private LocalDateTime createdOn;
    
    @UpdateTimestamp
    private LocalDateTime updatedOn;
}
```

### Custom Validation

```java
@Component
public class TimeEntryValidator implements Validator {
    
    @Autowired
    private SettingsService settings;
    
    @Override
    public void validate(Object target, Errors errors) {
        TimeEntry entry = (TimeEntry) target;
        
        // Zero hours check
        if (entry.getHours() != null && entry.getHours() == 0.0 
            && !settings.isTimelogAccept0Hours()) {
            errors.rejectValue("hours", "invalid", "Hours is invalid");
        }
        
        // Max hours per day check
        double maxHours = settings.getTimelogMaxHoursPerDay();
        if (maxHours > 0) {
            double existingHours = getOtherHoursForUserAndDay(entry);
            if (existingHours + entry.getHours() > maxHours) {
                errors.reject("error_exceeds_maximum_hours_per_day");
            }
        }
        
        // Future date check
        if (!settings.isTimelogAcceptFutureDates() 
            && entry.getSpentOn().isAfter(LocalDate.now())) {
            errors.reject("error_spent_on_future_date");
        }
        
        // Issue belongs to project check
        if (entry.getIssue() != null 
            && !entry.getIssue().getProject().equals(entry.getProject())) {
            errors.rejectValue("issue", "invalid", "Issue is invalid");
        }
        
        // Closed issue check
        if (!settings.isTimelogAcceptClosedIssues() 
            && entry.getIssue() != null 
            && entry.getIssue().isClosed()) {
            errors.reject("error_spent_on_closed_issue");
        }
    }
}
```

## Webhook Implementation

```java
@Service
public class WebhookService {
    
    @Autowired
    private WebhookRepository webhookRepository;
    
    @Autowired
    private RestTemplate restTemplate;
    
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleTimeEntryCreated(TimeEntryCreatedEvent event) {
        trigger("time_entry.created", event.getTimeEntry());
    }
    
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleTimeEntryUpdated(TimeEntryUpdatedEvent event) {
        trigger("time_entry.updated", event.getTimeEntry());
    }
    
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleTimeEntryDeleted(TimeEntryDeletedEvent event) {
        trigger("time_entry.deleted", event.getTimeEntry());
    }
    
    private void trigger(String eventName, TimeEntry entry) {
        List<Webhook> webhooks = webhookRepository.findByEvent(eventName);
        for (Webhook webhook : webhooks) {
            try {
                restTemplate.postForEntity(
                    webhook.getUrl(), 
                    new WebhookPayload(eventName, entry),
                    Void.class
                );
            } catch (Exception e) {
                log.error("Webhook delivery failed", e);
            }
        }
    }
}
```

## Response Formatting

### JSON Response Structure

```java
@RestController
@RequestMapping("/time_entries")
public class TimeEntryController {
    
    @GetMapping(".json")
    public ResponseEntity<TimeEntryListResponse> list(
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "25") int limit) {
        
        Page<TimeEntry> page = service.findVisible(
            getCurrentUser(), 
            PageRequest.of(offset / limit, limit)
        );
        
        return ResponseEntity.ok(new TimeEntryListResponse(
            page.getContent().stream()
                .map(this::toDto)
                .collect(Collectors.toList()),
            page.getTotalElements(),
            offset,
            limit
        ));
    }
    
    @GetMapping("/{id}.json")
    public ResponseEntity<TimeEntryResponse> show(@PathVariable Long id) {
        TimeEntry entry = service.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException());
        
        if (!authService.canView(getCurrentUser(), entry)) {
            throw new ForbiddenException();
        }
        
        return ResponseEntity.ok(new TimeEntryResponse(toDto(entry)));
    }
    
    @PostMapping(".json")
    public ResponseEntity<TimeEntryResponse> create(
            @Valid @RequestBody TimeEntryRequest request) {
        
        TimeEntry entry = service.create(request, getCurrentUser());
        
        return ResponseEntity
            .created(URI.create("/time_entries/" + entry.getId() + ".json"))
            .body(new TimeEntryResponse(toDto(entry)));
    }
    
    @PutMapping("/{id}.json")
    public ResponseEntity<Void> update(
            @PathVariable Long id,
            @Valid @RequestBody TimeEntryRequest request) {
        
        service.update(id, request, getCurrentUser());
        return ResponseEntity.noContent().build();
    }
    
    @DeleteMapping("/{id}.json")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id, getCurrentUser());
        return ResponseEntity.noContent().build();
    }
    
    private TimeEntryDto toDto(TimeEntry entry) {
        return TimeEntryDto.builder()
            .id(entry.getId())
            .project(new ProjectRef(entry.getProject()))
            .issue(entry.getIssue() != null ? new IssueRef(entry.getIssue()) : null)
            .user(new UserRef(entry.getUser()))
            .activity(new ActivityRef(entry.getActivity()))
            .hours(Math.round(entry.getHours() * 100.0) / 100.0) // Round to 2 decimals
            .comments(entry.getComments())
            .spentOn(entry.getSpentOn())
            .createdOn(entry.getCreatedOn())
            .updatedOn(entry.getUpdatedOn())
            .build();
    }
}
```

### Error Response Handling

```java
@ControllerAdvice
public class GlobalExceptionHandler {
    
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException ex) {
        
        List<String> errors = ex.getBindingResult()
            .getAllErrors()
            .stream()
            .map(DefaultMessageSourceResolvable::getDefaultMessage)
            .collect(Collectors.toList());
        
        return ResponseEntity
            .unprocessableEntity()
            .body(new ErrorResponse(errors));
    }
    
    @ExceptionHandler(ForbiddenException.class)
    public ResponseEntity<Void> handleForbidden(ForbiddenException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
    }
    
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<Void> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.notFound().build();
    }
}

public record ErrorResponse(List<String> errors) {}
```

## Testing Strategy

### Contract Tests

Run the golden master tests against the Spring Boot implementation:

```java
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
public class TimeEntriesContractTest {
    
    @Autowired
    private TestRestTemplate restTemplate;
    
    @Test
    void listTimeEntries_returnsCorrectStructure() {
        ResponseEntity<String> response = restTemplate
            .withBasicAuth("jsmith", "jsmith")
            .getForEntity("/time_entries.json", String.class);
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        
        DocumentContext json = JsonPath.parse(response.getBody());
        assertThat(json.read("$.time_entries", List.class)).isNotNull();
        assertThat(json.read("$.total_count", Integer.class)).isNotNull();
        assertThat(json.read("$.offset", Integer.class)).isNotNull();
        assertThat(json.read("$.limit", Integer.class)).isNotNull();
    }
    
    @Test
    void createTimeEntry_returnsCreatedWithLocation() {
        TimeEntryRequest request = new TimeEntryRequest();
        request.setIssueId(1L);
        request.setSpentOn(LocalDate.of(2010, 12, 2));
        request.setHours(3.5);
        request.setActivityId(11L);
        
        ResponseEntity<String> response = restTemplate
            .withBasicAuth("jsmith", "jsmith")
            .postForEntity("/time_entries.json", 
                Map.of("time_entry", request), 
                String.class);
        
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).isNotNull();
    }
}
```

### Snapshot Comparison

Use the snapshots in `1/GOLDEN_TESTS/snapshots/` to verify response structure matches Rails exactly.

## Migration Checklist

### Pre-Migration

- [ ] Set up Spring Boot project with JPA and shared database connection
- [ ] Implement entity mappings for all required tables
- [ ] Implement authentication filters (API Key, Basic Auth)
- [ ] Implement authorization service with permission checking
- [ ] Implement visibility filtering in repository layer

### Implementation

- [ ] Implement TimeEntryController with all endpoints
- [ ] Implement TimeEntryService with business logic
- [ ] Implement validation (standard + custom)
- [ ] Implement webhook event publishing
- [ ] Implement error response formatting

### Testing

- [ ] Run golden master tests against Spring Boot
- [ ] Verify all response structures match snapshots
- [ ] Test all validation scenarios
- [ ] Test all authorization scenarios
- [ ] Test webhook delivery

### Deployment

- [ ] Configure routing to send Time Tracking requests to Spring Boot
- [ ] Monitor for errors and response time differences
- [ ] Gradually increase traffic percentage
- [ ] Decommission Rails Time Tracking code when stable

## Known Behaviors to Preserve

1. **Hours Rounding**: Hours are always rounded to 2 decimal places in API responses
2. **Empty Body on Success**: PUT and DELETE return 204 with empty body on success
3. **Location Header**: POST returns Location header with new resource URL
4. **Null vs Omitted**: Issue is omitted from response when null, not included as null
5. **Denormalized Fields**: tyear, tmonth, tweek are computed from spent_on on save
6. **Author vs User**: author_id is who created the entry, user_id is who the time is for

## Contact

For questions about this specification, refer to:
- Original Rails code: `app/controllers/timelog_controller.rb`, `app/models/time_entry.rb`
- Existing tests: `test/integration/api_test/time_entries_test.rb`
- Golden master tests: `1/GOLDEN_TESTS/time_entries_api_test.rb`
