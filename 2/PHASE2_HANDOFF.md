# Phase 2: Handoff Document

This document provides guidance for future agents adding new modules and services to the Spring Boot landing zone.

## Overview

The Spring Boot landing zone is designed to support incremental migration of Redmine functionality from Rails to Spring Boot. This document explains how to add new domain modules while maintaining consistency with established patterns.

## Adding a New Module

### Step 1: Define the Bounded Context

Before implementing, document the bounded context:

1. **Identify entities**: What database tables are involved?
2. **Define ownership**: Which tables will Spring Boot own vs read-only?
3. **Map dependencies**: What other contexts does this depend on?
4. **List permissions**: What authorization rules apply?

Create a specification document similar to `1/PHASE1_HANDOFF.md`.

### Step 2: Create Entity Classes

Add JPA entities in `src/main/java/com/redmine/model/entity/`:

```java
@Entity
@Table(name = "your_table")
public class YourEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    // Map all columns from the database
    @Column(name = "column_name", nullable = false)
    private String columnName;
    
    // For read-only reference tables, use @ManyToOne with insertable/updatable = false
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", insertable = false, updatable = false)
    private Project project;
    
    // Timestamps
    @Column(name = "created_on", nullable = false)
    private Instant createdOn;
    
    @Column(name = "updated_on", nullable = false)
    private Instant updatedOn;
    
    @PrePersist
    public void prePersist() {
        Instant now = Instant.now();
        if (createdOn == null) createdOn = now;
        updatedOn = now;
    }
    
    @PreUpdate
    public void preUpdate() {
        updatedOn = Instant.now();
    }
}
```

### Step 3: Create Repository Interface

Add repository in `src/main/java/com/redmine/repository/`:

```java
@Repository
public interface YourEntityRepository extends JpaRepository<YourEntity, Long> {
    
    // Add custom queries as needed
    Page<YourEntity> findByProjectId(Long projectId, Pageable pageable);
    
    @Query("""
        SELECT e FROM YourEntity e
        WHERE (:projectId IS NULL OR e.projectId = :projectId)
        AND (:userId IS NULL OR e.userId = :userId)
        """)
    Page<YourEntity> findWithFilters(
        @Param("projectId") Long projectId,
        @Param("userId") Long userId,
        Pageable pageable);
}
```

### Step 4: Create DTOs

Add DTOs in `src/main/java/com/redmine/model/dto/`:

**Request DTO:**
```java
public class YourEntityRequest {
    
    @NotNull(message = "Field cannot be blank")
    @JsonProperty("field_name")
    private String fieldName;
    
    // Getters and setters
}
```

**Response DTO:**
```java
@JsonInclude(JsonInclude.Include.NON_NULL)
public class YourEntityDto {
    
    private Long id;
    
    @JsonProperty("field_name")
    private String fieldName;
    
    @JsonProperty("created_on")
    private Instant createdOn;
    
    // Nested references
    public static class ProjectRef {
        private Long id;
        private String name;
    }
}
```

**List Response:**
```java
public class YourEntityListResponse {
    
    @JsonProperty("your_entities")
    private List<YourEntityDto> entities;
    
    @JsonProperty("total_count")
    private long totalCount;
    
    private int offset;
    private int limit;
}
```

### Step 5: Create Service Layer

Add service in `src/main/java/com/redmine/service/`:

```java
@Service
public class YourEntityService {
    
    private final YourEntityRepository repository;
    private final AuthorizationService authorizationService;
    
    @Transactional(readOnly = true)
    public Page<YourEntity> findWithFilters(User user, Long projectId, ...) {
        // Implement filtering with authorization
    }
    
    @Transactional(readOnly = true)
    public YourEntity findById(Long id, User user) {
        YourEntity entity = repository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("YourEntity", id));
        
        // Check authorization
        if (!authorizationService.canView(user, entity)) {
            throw new ForbiddenException();
        }
        
        return entity;
    }
    
    @Transactional
    public YourEntity create(YourEntityRequest request, User user) {
        // Validate and create
    }
    
    @Transactional
    public YourEntity update(Long id, YourEntityRequest request, User user) {
        // Validate and update
    }
    
    @Transactional
    public void delete(Long id, User user) {
        // Validate and delete
    }
    
    public YourEntityDto toDto(YourEntity entity) {
        // Convert entity to DTO
    }
}
```

### Step 6: Create Controller

Add controller in `src/main/java/com/redmine/controller/`:

```java
@RestController
@RequestMapping("/your_entities")
public class YourEntityController {
    
    private final YourEntityService service;
    
    @GetMapping({".json", ""})
    @Timed(value = "your_entities.list", description = "List entities")
    public ResponseEntity<YourEntityListResponse> list(
            @RequestParam(name = "project_id", required = false) Long projectId,
            @RequestParam(defaultValue = "0") int offset,
            @RequestParam(defaultValue = "25") int limit,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @GetMapping({"/{id}.json", "/{id}"})
    @Timed(value = "your_entities.show", description = "Show entity")
    public ResponseEntity<YourEntityResponse> show(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @PostMapping({".json", ""})
    @Timed(value = "your_entities.create", description = "Create entity")
    public ResponseEntity<YourEntityResponse> create(
            @Valid @RequestBody Map<String, YourEntityRequest> body,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @PutMapping({"/{id}.json", "/{id}"})
    @Timed(value = "your_entities.update", description = "Update entity")
    public ResponseEntity<YourEntityResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody Map<String, YourEntityRequest> body,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
    
    @DeleteMapping({"/{id}.json", "/{id}"})
    @Timed(value = "your_entities.delete", description = "Delete entity")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal User user) {
        // Implementation
    }
}
```

### Step 7: Add Authorization Rules

Update `AuthorizationService` with new permission checks:

```java
public boolean canViewYourEntity(User user, Project project) {
    return hasPermission(user, project, "view_your_entities");
}

public boolean canCreateYourEntity(User user, Project project) {
    return hasPermission(user, project, "create_your_entities");
}

public boolean canEditYourEntity(User user, YourEntity entity) {
    Project project = entity.getProject();
    
    if (hasPermission(user, project, "edit_your_entities")) {
        return true;
    }
    
    if (user.getId().equals(entity.getUserId()) 
        && hasPermission(user, project, "edit_own_your_entities")) {
        return true;
    }
    
    return false;
}
```

### Step 8: Write Tests

**Unit Tests:**
```java
@ExtendWith(MockitoExtension.class)
class YourEntityServiceTest {
    
    @Mock
    private YourEntityRepository repository;
    
    @Mock
    private AuthorizationService authorizationService;
    
    @InjectMocks
    private YourEntityService service;
    
    @Test
    void findById_existingEntity_returnsEntity() {
        // Test implementation
    }
    
    @Test
    void findById_nonExistingEntity_throwsNotFoundException() {
        // Test implementation
    }
}
```

**Integration Tests:**
```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class YourEntityControllerTest {
    
    @Autowired
    private MockMvc mockMvc;
    
    @Test
    @WithMockUser
    void list_returnsOk() throws Exception {
        mockMvc.perform(get("/your_entities.json"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.your_entities").isArray());
    }
}
```

### Step 9: Update Documentation

1. Update `SPRING_LANDING_ZONE.md` with new endpoints
2. Add API documentation to OpenAPI spec
3. Document any new configuration options

## Conventions to Follow

### Naming Conventions

| Type | Convention | Example |
|------|------------|---------|
| Entity | Singular, PascalCase | `TimeEntry` |
| Repository | Entity + Repository | `TimeEntryRepository` |
| Service | Entity + Service | `TimeEntryService` |
| Controller | Entity + Controller | `TimeEntryController` |
| DTO | Entity + Dto/Request/Response | `TimeEntryDto` |
| Table | Plural, snake_case | `time_entries` |
| Column | snake_case | `spent_on` |
| JSON field | snake_case | `spent_on` |

### API Conventions

1. **Endpoints**: Use plural nouns (`/time_entries`, not `/time_entry`)
2. **JSON format**: Support both `.json` suffix and content negotiation
3. **Pagination**: Use `offset` and `limit` parameters
4. **Response wrapping**: Wrap single resources in named object
5. **Error format**: Return `{"errors": ["message1", "message2"]}`

### Code Style

1. Use Google Java Format (enforced by `fmt-maven-plugin`)
2. No comments unless absolutely necessary
3. Use constructor injection (not `@Autowired` on fields)
4. Use `Optional` for nullable returns
5. Use `@Transactional` at service layer

### Logging

1. Use SLF4J with `LoggerFactory`
2. Include entity IDs in log messages
3. Use appropriate log levels
4. Don't log sensitive data

```java
private static final Logger log = LoggerFactory.getLogger(YourService.class);

log.info("Created entity {} for user {} on project {}", 
    entity.getId(), user.getId(), entity.getProjectId());
```

### Exception Handling

Use the standard exception classes:

| Exception | HTTP Status | Use Case |
|-----------|-------------|----------|
| `ValidationException` | 422 | Validation errors |
| `ResourceNotFoundException` | 404 | Entity not found |
| `ForbiddenException` | 403 | Permission denied |
| `UnauthorizedException` | 401 | Authentication required |

## Checklist for New Modules

- [ ] Bounded context documented
- [ ] Entity classes created
- [ ] Repository interface created
- [ ] DTOs created (Request, Response, List)
- [ ] Service layer implemented
- [ ] Controller implemented
- [ ] Authorization rules added
- [ ] Unit tests written
- [ ] Integration tests written
- [ ] Documentation updated
- [ ] Code formatted (`./run.sh format`)
- [ ] Tests passing (`./run.sh test`)
- [ ] Build successful (`./run.sh build`)

## Migration Workflow

### Phase 1: Shadow Mode

1. Deploy Spring Boot alongside Rails
2. Mirror requests to both systems
3. Compare responses, log differences
4. No user impact

### Phase 2: Canary Release

1. Route small percentage of traffic to Spring Boot
2. Monitor error rates and latency
3. Gradually increase traffic percentage
4. Rollback if issues detected

### Phase 3: Full Migration

1. Route all traffic to Spring Boot
2. Monitor for 2 weeks
3. Remove Rails code for migrated endpoints
4. Update documentation

## Support

For questions or issues:

1. Review existing documentation in `/2/` directory
2. Check Phase 0 and Phase 1 artifacts for context
3. Consult the original Rails implementation
4. Follow established patterns in existing code

## Related Documents

- `2/SPRING_LANDING_ZONE.md` - Architecture and deployment
- `2/AUTH_STRATEGY.md` - Authentication and authorization
- `2/DATA_STRATEGY.md` - Database access patterns
- `2/OBSERVABILITY.md` - Logging and metrics
- `1/PHASE1_HANDOFF.md` - Time Tracking specifications
- `0/PHASE0_HANDOFF.md` - Migration planning
