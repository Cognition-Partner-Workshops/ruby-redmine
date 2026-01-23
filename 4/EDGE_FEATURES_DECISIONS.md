# Phase 4: Edge Features Decisions

## Overview

This document records the disposition decisions for edge and long-tail features. Each feature is evaluated for migration, deferral, or permanent retention in Rails.

---

## Decision Criteria

| Criterion | Weight | Description |
|-----------|--------|-------------|
| Usage Frequency | High | How often is this feature used? |
| Business Value | High | Impact on core workflows |
| Complexity | Medium | Implementation and testing effort |
| Dependencies | Medium | Coupling to other systems |
| Risk | High | Potential for disruption |

### Disposition Options

| Disposition | Description |
|-------------|-------------|
| **Migrate** | Include in Phase 4 migration |
| **Defer** | Migrate in future phase (Phase 5+) |
| **Retain** | Keep in Rails permanently |

---

## Edge Feature Decisions

### E-1: Time Reports & CSV Export

| Attribute | Value |
|-----------|-------|
| **Disposition** | Migrate |
| **Priority** | High |
| **Wave** | 3 |
| **Dependencies** | D-1 (Time Tracking) |

**Rationale:**
- High usage for billing and resource planning
- Clear boundaries with Time Tracking domain
- Well-defined output format (CSV)
- Low risk - read-only operation

**Scope:**
- Time report generation with grouping criteria
- CSV export of time entries
- Report filtering and date ranges

**Acceptance Criteria:**
- Report output matches Rails format exactly
- CSV export includes all fields
- Performance within acceptable limits (< 5s for large reports)

---

### E-2: Admin Settings

| Attribute | Value |
|-----------|-------|
| **Disposition** | Defer |
| **Priority** | Low |
| **Target Phase** | Phase 5+ |
| **Dependencies** | All domains |

**Rationale:**
- Low frequency usage (admin only)
- High complexity (affects all domains)
- Cross-cutting impact on system behavior
- Low risk to defer - Rails admin UI works fine

**Deferred Scope:**
- Application settings management
- Enumeration management (activities, priorities, etc.)
- Plugin configuration
- System information

**Conditions for Migration:**
- All core domains migrated
- Settings API defined and stable
- Admin UI migration planned

---

### E-3: Repository Integration (SCM)

| Attribute | Value |
|-----------|-------|
| **Disposition** | Defer |
| **Priority** | Low |
| **Target Phase** | Phase 6+ |
| **Dependencies** | Issue Tracking |

**Rationale:**
- External system coupling (Git, SVN, etc.)
- Complex adapter implementations
- Shell command execution security concerns
- Low usage relative to core features
- JGit/SVNKit evaluation needed

**Deferred Scope:**
- Repository browsing
- Changeset viewing
- Commit-issue linking
- Diff viewing

**Conditions for Migration:**
- Issue Tracking fully migrated
- Java SCM library evaluation complete
- Security review for command execution

---

### E-4: News & Forums

| Attribute | Value |
|-----------|-------|
| **Disposition** | Defer |
| **Priority** | Low |
| **Target Phase** | Phase 5+ |
| **Dependencies** | U-4 (Notifications), U-5 (Attachments) |

**Rationale:**
- Low usage in most deployments
- Notification system coupling
- Watcher integration complexity
- Threading/reply complexity

**Deferred Scope:**
- News articles CRUD
- Forum boards and messages
- Comments on news
- Watcher notifications

**Conditions for Migration:**
- Notification adapter complete
- Attachment service complete
- Watcher system migrated

---

### E-5: Custom Fields

| Attribute | Value |
|-----------|-------|
| **Disposition** | Defer |
| **Priority** | Medium |
| **Target Phase** | Phase 5 |
| **Dependencies** | All domains using custom fields |

**Rationale:**
- Cross-cutting concern affecting multiple domains
- Complex type system (15+ field formats)
- STI-based inheritance in Rails
- High impact if implemented incorrectly

**Deferred Scope:**
- Custom field definitions
- Custom field values storage
- Field format validation
- Dynamic form generation

**Conditions for Migration:**
- Core domains stable
- Custom field usage patterns analyzed
- Type system design approved

---

### E-6: Gantt Charts

| Attribute | Value |
|-----------|-------|
| **Disposition** | Retain |
| **Priority** | N/A |
| **Dependencies** | Issue Tracking |

**Rationale:**
- Complex rendering logic (HTML, PDF, Image)
- Tight coupling to Issue hierarchy
- Specialized libraries needed
- UI-heavy feature better suited for Rails

**Retained Scope:**
- Gantt chart HTML rendering
- PDF export
- Image generation

**Notes:**
- May expose read-only API from Spring Boot in future
- Rails will continue to handle rendering

---

### E-7: Calendar View

| Attribute | Value |
|-----------|-------|
| **Disposition** | Retain |
| **Priority** | N/A |
| **Dependencies** | Issue Tracking |

**Rationale:**
- UI-heavy feature
- Date-based issue aggregation
- Low API surface
- Better suited for Rails rendering

**Retained Scope:**
- Calendar HTML rendering
- Issue date filtering

---

### E-8: Activity Feed

| Attribute | Value |
|-----------|-------|
| **Disposition** | Defer |
| **Priority** | Low |
| **Target Phase** | Phase 6+ |
| **Dependencies** | All domains |

**Rationale:**
- Aggregates events from all domains
- Read-only feature
- Can be rebuilt from event sources
- Low priority for API migration

**Deferred Scope:**
- Activity aggregation
- Activity filtering
- Atom feed generation

**Conditions for Migration:**
- Event sourcing infrastructure in place
- All core domains migrated

---

### E-9: Email Receiving (Inbound)

| Attribute | Value |
|-----------|-------|
| **Disposition** | Retain |
| **Priority** | N/A |
| **Dependencies** | Issue Tracking |

**Rationale:**
- Complex email parsing logic
- Security considerations
- Low frequency usage
- Rails implementation stable

**Retained Scope:**
- Email-to-issue creation
- Email-to-reply processing
- Attachment extraction

---

### E-10: LDAP Authentication

| Attribute | Value |
|-----------|-------|
| **Disposition** | Defer |
| **Priority** | Medium |
| **Target Phase** | Phase 5 |
| **Dependencies** | U-1 (Auth) |

**Rationale:**
- External system integration
- Security-critical feature
- Java LDAP libraries available
- Needed for enterprise deployments

**Deferred Scope:**
- LDAP authentication
- LDAP user sync
- On-the-fly user creation

**Conditions for Migration:**
- Auth adapter complete
- LDAP library evaluation
- Security review

---

## Summary by Disposition

### Migrate (Wave 3)

| Feature | Priority |
|---------|----------|
| E-1: Time Reports & CSV Export | High |

### Defer (Phase 5+)

| Feature | Target Phase | Priority |
|---------|--------------|----------|
| E-5: Custom Fields | Phase 5 | Medium |
| E-10: LDAP Authentication | Phase 5 | Medium |
| E-2: Admin Settings | Phase 5+ | Low |
| E-4: News & Forums | Phase 5+ | Low |
| E-3: Repository Integration | Phase 6+ | Low |
| E-8: Activity Feed | Phase 6+ | Low |

### Retain in Rails

| Feature | Rationale |
|---------|-----------|
| E-6: Gantt Charts | UI-heavy, complex rendering |
| E-7: Calendar View | UI-heavy, low API surface |
| E-9: Email Receiving | Complex parsing, security |

---

## Approval Status

| Feature | Decision | Approved By | Date |
|---------|----------|-------------|------|
| E-1 | Migrate | Pending | - |
| E-2 | Defer | Pending | - |
| E-3 | Defer | Pending | - |
| E-4 | Defer | Pending | - |
| E-5 | Defer | Pending | - |
| E-6 | Retain | Pending | - |
| E-7 | Retain | Pending | - |
| E-8 | Defer | Pending | - |
| E-9 | Retain | Pending | - |
| E-10 | Defer | Pending | - |

---

## Related Documents

| Document | Purpose |
|----------|---------|
| `4/PHASE4_PLAN.md` | Overall migration plan |
| `4/DOMAIN_MIGRATION_STATUS.md` | Domain slice status |
| `0/BOUNDED_CONTEXTS.md` | Context analysis |
| `0/FIRST_SLICE.md` | First slice rationale |
