# Phase 4: Unlockers Index

## Overview

This document catalogs all shared services (unlockers) that enable domain migrations. Each unlocker provides foundational capabilities consumed by multiple domain slices.

---

## U-1: Auth/Identity Adapter

**Status:** Partially Implemented (Phase 2)

**Purpose:** Authenticate requests and establish user context for Spring Boot services.

**Location:** `2/CODEBASE/src/main/java/com/redmine/security/`

**Existing Components:**
- `ApiKeyAuthenticationFilter` - X-Redmine-API-Key header and query param authentication
- `RedmineAuthenticationProvider` - HTTP Basic authentication against users table
- `RedmineAuthentication` - Authentication token holding user context

**Interface:**
```java
public interface AuthenticationService {
    User authenticate(HttpServletRequest request);
    User validateApiKey(String apiKey);
    User validateBasicAuth(String username, String password);
    boolean isSessionValid(String sessionToken);
}
```

**Consumers:** All domain slices

**Remaining Work:**
- [ ] Session token validation (for web UI migration)
- [ ] OAuth2 token validation (if applicable)
- [ ] Two-factor authentication support
- [ ] Rate limiting per authentication method

---

## U-2: Permissions Service

**Status:** Partially Implemented (Phase 2)

**Purpose:** Evaluate role-based permissions for project-scoped and global actions.

**Location:** `2/CODEBASE/src/main/java/com/redmine/security/AuthorizationService.java`

**Existing Components:**
- `AuthorizationService.hasPermission()` - Basic permission checking
- `AuthorizationService.canViewTimeEntries()` - Time entry specific checks
- `AuthorizationService.canEditTimeEntry()` - Edit permission with ownership check

**Interface:**
```java
public interface PermissionService {
    boolean hasPermission(User user, Project project, String permission);
    boolean hasGlobalPermission(User user, String permission);
    Set<String> getPermissions(User user, Project project);
    boolean canAccessProject(User user, Project project);
    List<Project> getAccessibleProjects(User user);
}
```

**Permission Keys:**
| Permission | Description |
|------------|-------------|
| `view_time_entries` | View time entries in project |
| `log_time` | Create time entries |
| `edit_time_entries` | Edit any time entries |
| `edit_own_time_entries` | Edit own time entries only |
| `log_time_for_other_users` | Log time for others |
| `view_project` | View project details |
| `manage_members` | Manage project membership |

**Consumers:** All domain slices

**Remaining Work:**
- [ ] Complete permission key coverage for all domains
- [ ] Visibility filtering (time_entries_visibility, issues_visibility)
- [ ] Admin role bypass logic
- [ ] Anonymous/non-member role handling
- [ ] Permission caching for performance

---

## U-3: Error Mapping Utilities

**Status:** Implemented (Phase 2)

**Purpose:** Standardize error responses to match Rails API format.

**Location:** `2/CODEBASE/src/main/java/com/redmine/exception/`

**Existing Components:**
- `GlobalExceptionHandler` - Central exception handling
- `ValidationException` - 422 Unprocessable Entity
- `ResourceNotFoundException` - 404 Not Found
- `ForbiddenException` - 403 Forbidden
- `UnauthorizedException` - 401 Unauthorized
- `ErrorResponse` - Standard error response DTO

**Interface:**
```java
public class ErrorResponse {
    private List<String> errors;
}

// Response format matches Rails:
// {"errors": ["Field cannot be blank", "Value is invalid"]}
```

**HTTP Status Mapping:**
| Exception | HTTP Status | Rails Equivalent |
|-----------|-------------|------------------|
| `ValidationException` | 422 | Validation errors |
| `ResourceNotFoundException` | 404 | Record not found |
| `ForbiddenException` | 403 | Permission denied |
| `UnauthorizedException` | 401 | Not authenticated |

**Consumers:** All domain slices

**Remaining Work:**
- [ ] XML error response format support
- [ ] Field-level error mapping (attribute -> message)
- [ ] I18n error message translation

---

## U-4: Notification Adapter

**Status:** Not Implemented

**Purpose:** Bridge email notifications and webhook events between Rails and Spring Boot.

**Planned Location:** `2/CODEBASE/src/main/java/com/redmine/notification/`

**Interface:**
```java
public interface NotificationService {
    void sendEmail(EmailNotification notification);
    void publishWebhook(String eventType, Object payload);
    void notifyWatchers(Watchable entity, String action);
}

public interface WebhookService {
    void trigger(String eventName, Object payload);
    List<Webhook> findByEvent(String eventName);
}
```

**Webhook Events:**
| Event | Trigger |
|-------|---------|
| `time_entry.created` | After time entry creation |
| `time_entry.updated` | After time entry update |
| `time_entry.deleted` | After time entry deletion |
| `issue.created` | After issue creation |
| `issue.updated` | After issue update |

**Consumers:** Time Tracking, Issue Tracking, Wiki, Documents

**Work Items:**
- [ ] WebhookService implementation
- [ ] Async webhook delivery with retry
- [ ] Email notification templates
- [ ] Watcher notification logic
- [ ] Event publishing after transaction commit

---

## U-5: Attachment Service

**Status:** Not Implemented

**Purpose:** Handle file uploads, downloads, and thumbnail generation.

**Planned Location:** `2/CODEBASE/src/main/java/com/redmine/attachment/`

**Interface:**
```java
public interface AttachmentService {
    Attachment upload(MultipartFile file, User author);
    Resource download(Long attachmentId, User user);
    Resource getThumbnail(Long attachmentId, int size);
    void delete(Long attachmentId, User user);
    List<Attachment> findByContainer(String containerType, Long containerId);
}
```

**Database Table:** `attachments`
| Column | Type | Description |
|--------|------|-------------|
| id | bigint | Primary key |
| container_id | integer | Polymorphic FK |
| container_type | varchar | Entity type |
| filename | varchar | Original filename |
| disk_filename | varchar | Storage filename |
| filesize | bigint | File size in bytes |
| content_type | varchar | MIME type |
| digest | varchar | MD5 hash |
| author_id | integer | FK to users |

**Consumers:** Wiki, Documents, Issues, News, Messages

**Work Items:**
- [ ] File storage adapter (local filesystem)
- [ ] Thumbnail generation (MiniMagick equivalent)
- [ ] Content-type validation
- [ ] Size limit enforcement
- [ ] Polymorphic container support

---

## U-6: Audit/Logging Service

**Status:** Partially Implemented (Phase 2/3)

**Purpose:** Structured logging with correlation ID propagation for request tracing.

**Location:** `2/CODEBASE/src/main/java/com/redmine/util/CorrelationIdFilter.java`

**Existing Components:**
- `CorrelationIdFilter` - Extracts/generates X-Correlation-ID header
- MDC integration for log correlation

**Interface:**
```java
public interface AuditService {
    void logAction(String action, Object entity, User user);
    void logChange(Object entity, Map<String, Change> changes, User user);
    List<AuditEntry> getHistory(String entityType, Long entityId);
}

public class Change {
    private String field;
    private Object oldValue;
    private Object newValue;
}
```

**Consumers:** All domain slices (for change tracking)

**Remaining Work:**
- [ ] Journal/JournalDetail equivalent for change tracking
- [ ] Structured audit log format
- [ ] Audit log retention policy
- [ ] Integration with Rails journal system during migration

---

## Unlocker Dependency Matrix

| Domain Slice | U-1 Auth | U-2 Perms | U-3 Errors | U-4 Notify | U-5 Attach | U-6 Audit |
|--------------|----------|-----------|------------|------------|------------|-----------|
| Time Tracking | Required | Required | Required | Required | - | Optional |
| Projects (Read) | Required | Required | Required | - | - | - |
| Wiki | Required | Required | Required | Optional | Required | Optional |
| Documents | Required | Required | Required | Optional | Required | Optional |
| Issues | Required | Required | Required | Required | Required | Required |

---

## Implementation Priority

Based on domain slice dependencies:

| Priority | Unlocker | Rationale |
|----------|----------|-----------|
| 1 | U-1: Auth/Identity | Foundation for all slices |
| 1 | U-2: Permissions | Foundation for all slices |
| 1 | U-3: Error Mapping | Already complete, verify coverage |
| 2 | U-4: Notifications | Required for Time Tracking webhooks |
| 2 | U-6: Audit/Logging | Correlation already exists, extend |
| 3 | U-5: Attachments | Required for Wiki/Documents |

---

## Related Documents

| Document | Purpose |
|----------|---------|
| `4/PHASE4_PLAN.md` | Overall migration plan |
| `2/AUTH_STRATEGY.md` | Authentication design |
| `2/OBSERVABILITY.md` | Logging and metrics |
| `1/API_CATALOG.md` | API authorization requirements |
