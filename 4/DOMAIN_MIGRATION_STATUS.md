# Phase 4: Domain Migration Status

## Overview

This document tracks the migration status of each domain slice, including gate completion, routing state, and verification results.

---

## Domain Slice Status Summary

| ID | Domain | Wave | Status | Routing | Traffic % |
|----|--------|------|--------|---------|-----------|
| D-1 | Time Tracking | 2 | Ready | Rails Only | 0% |
| D-2 | Project Management (Read) | 2 | Pending | Rails Only | 0% |
| D-3 | Wiki System | 2 | Pending | Rails Only | 0% |
| D-4 | Document Management | 2 | Pending | Rails Only | 0% |

---

## D-1: Time Tracking

### Overview

| Attribute | Value |
|-----------|-------|
| Priority | Critical |
| Wave | 2 |
| Status | Ready for Migration |
| Unlocker Dependencies | U-1 (Auth), U-2 (Permissions), U-3 (Errors), U-4 (Notifications) |

### Entry Gates

| Gate | Status | Notes |
|------|--------|-------|
| Phase 1 contracts exist | Complete | `1/API_CATALOG.md`, `1/openapi.yaml` |
| Golden master tests exist | Complete | `1/GOLDEN_TESTS/` |
| Required unlockers complete | Partial | U-1, U-2, U-3 partial; U-4 pending |
| Rails seam exists | Complete | `3/INTEGRATION_FACADE/time_entry_facade.rb` |
| Feature flag configured | Complete | `routing_time_entries` flag |

### Implementation Status

| Component | Status | Location |
|-----------|--------|----------|
| Entity | Complete | `2/CODEBASE/.../model/entity/TimeEntry.java` |
| Repository | Complete | `2/CODEBASE/.../repository/TimeEntryRepository.java` |
| Service | Complete | `2/CODEBASE/.../service/TimeEntryService.java` |
| Controller | Complete | `2/CODEBASE/.../controller/TimeEntryController.java` |
| DTOs | Complete | `2/CODEBASE/.../model/dto/TimeEntry*.java` |

### API Endpoints

| Endpoint | Method | Implemented | Tested |
|----------|--------|-------------|--------|
| `/time_entries` | GET | Yes | Yes |
| `/time_entries/:id` | GET | Yes | Yes |
| `/time_entries` | POST | Yes | Yes |
| `/time_entries/:id` | PUT | Yes | Yes |
| `/time_entries/:id` | DELETE | Yes | Yes |
| `/projects/:id/time_entries` | GET | Yes | Yes |
| `/projects/:id/time_entries` | POST | Yes | Yes |
| `/issues/:id/time_entries` | POST | Yes | Yes |

### Response Format Verification (2026-01-23)

All endpoints verified against Rails golden master tests:

| Check | Status | Notes |
|-------|--------|-------|
| Response JSON structure | Pass | Matches Rails exactly |
| Pagination (offset, limit, total_count) | Pass | Correct format |
| Error responses | Pass | Matches Rails format |
| HTTP status codes | Pass | PUT/DELETE return 204 No Content |
| Authorization (403/401) | Pass | Correct responses |
| custom_fields array | Pass | Empty array included |
| Activity name populated | Pass | Loaded from enumerations table |

### Fixes Applied

1. **PUT /time_entries/:id** - Changed from 200 OK with body to 204 No Content (matches Rails)
2. **DELETE /time_entries/:id** - Changed from 200 OK to 204 No Content (matches Rails)
3. **Activity name** - Now populated from Enumeration entity lookup
4. **custom_fields** - Added empty array to response (matches Rails)
5. **Project-scoped endpoints** - Added GET/POST /projects/:id/time_entries.json
6. **Issue-scoped endpoints** - Added POST /issues/:id/time_entries.json

### Exit Gates

| Gate | Status | Notes |
|------|--------|-------|
| Contracts pass | Complete | All endpoints match API contract |
| Golden master equivalence | Complete | Response structure verified |
| Canary routing works | Pending | Not started |
| Rollback tested | Pending | Not started |
| Observability dashboards | Pending | Metrics configured |

### Rollout Progress

| Phase | Target | Actual | Duration | Result |
|-------|--------|--------|----------|--------|
| Shadow Mode | < 1% mismatch | - | - | Not started |
| Canary 5% | < 0.1% errors | - | - | Not started |
| Canary 10% | < 0.1% errors | - | - | Not started |
| Canary 25% | < 0.1% errors | - | - | Not started |
| Canary 50% | < 0.1% errors | - | - | Not started |
| Full 100% | < 0.1% errors | - | - | Not started |

---

## D-2: Project Management (Read)

### Overview

| Attribute | Value |
|-----------|-------|
| Priority | High |
| Wave | 2 |
| Status | Pending |
| Unlocker Dependencies | U-1 (Auth), U-2 (Permissions) |

### Entry Gates

| Gate | Status | Notes |
|------|--------|-------|
| Phase 1 contracts exist | Pending | Need to create |
| Golden master tests exist | Pending | Need to create |
| Required unlockers complete | Pending | Waiting on Wave 1 |
| Rails seam exists | Pending | Need to create |
| Feature flag configured | Pending | Need to add |

### Scope

Read-only operations for project data:
- List projects (with visibility filtering)
- Show project details
- List project members
- List project versions

### Exit Gates

| Gate | Status | Notes |
|------|--------|-------|
| Contracts pass | Pending | - |
| Golden master equivalence | Pending | - |
| Canary routing works | Pending | - |
| Rollback tested | Pending | - |
| Observability dashboards | Pending | - |

---

## D-3: Wiki System

### Overview

| Attribute | Value |
|-----------|-------|
| Priority | Medium |
| Wave | 2 |
| Status | Pending |
| Unlocker Dependencies | U-1 (Auth), U-2 (Permissions), U-5 (Attachments) |

### Entry Gates

| Gate | Status | Notes |
|------|--------|-------|
| Phase 1 contracts exist | Pending | Need to create |
| Golden master tests exist | Pending | Need to create |
| Required unlockers complete | Pending | Waiting on Wave 1 |
| Rails seam exists | Pending | Need to create |
| Feature flag configured | Pending | Need to add |

### Scope

- List wiki pages
- Show wiki page content
- Create/update wiki pages
- Wiki page history
- Wiki attachments

### Exit Gates

| Gate | Status | Notes |
|------|--------|-------|
| Contracts pass | Pending | - |
| Golden master equivalence | Pending | - |
| Canary routing works | Pending | - |
| Rollback tested | Pending | - |
| Observability dashboards | Pending | - |

---

## D-4: Document Management

### Overview

| Attribute | Value |
|-----------|-------|
| Priority | Medium |
| Wave | 2 |
| Status | Pending |
| Unlocker Dependencies | U-1 (Auth), U-2 (Permissions), U-5 (Attachments) |

### Entry Gates

| Gate | Status | Notes |
|------|--------|-------|
| Phase 1 contracts exist | Pending | Need to create |
| Golden master tests exist | Pending | Need to create |
| Required unlockers complete | Pending | Waiting on Wave 1 |
| Rails seam exists | Pending | Need to create |
| Feature flag configured | Pending | Need to add |

### Scope

- List documents
- Show document details
- Create/update documents
- Document attachments
- Document categories

### Exit Gates

| Gate | Status | Notes |
|------|--------|-------|
| Contracts pass | Pending | - |
| Golden master equivalence | Pending | - |
| Canary routing works | Pending | - |
| Rollback tested | Pending | - |
| Observability dashboards | Pending | - |

---

## Routing Configuration

### Feature Flags

| Flag | Domain | Current State |
|------|--------|---------------|
| `routing_time_entries` | Time Tracking | Disabled |
| `routing_projects` | Projects | Not configured |
| `routing_wiki` | Wiki | Not configured |
| `routing_documents` | Documents | Not configured |

### Routing Strategies

| Strategy | Description |
|----------|-------------|
| `rails_only` | All traffic to Rails (default) |
| `shadow_mode` | Rails primary, mirror to Spring Boot |
| `percentage_rollout` | Split traffic by percentage |
| `spring_with_fallback` | Spring primary, fallback to Rails |
| `spring_only` | All traffic to Spring Boot |

---

## Verification Checklist

### Per-Slice Verification

- [ ] Unit tests pass
- [ ] Integration tests pass
- [ ] Contract tests pass against Rails snapshots
- [ ] Shadow mode mismatch rate < 1%
- [ ] Performance benchmarks meet targets
- [ ] Error handling matches Rails behavior
- [ ] Authorization rules verified

### Cross-Slice Verification

- [ ] No regression in migrated slices
- [ ] Shared unlockers work across all consumers
- [ ] Database integrity maintained
- [ ] No orphaned data

---

## Related Documents

| Document | Purpose |
|----------|---------|
| `4/PHASE4_PLAN.md` | Overall migration plan |
| `4/UNLOCKERS_INDEX.md` | Shared services status |
| `3/FEATURE_FLAGS.md` | Feature flag configuration |
| `3/ROUTING_DECISION_LOGGING.md` | Routing observability |
| `1/PHASE1_HANDOFF.md` | Time Tracking specifications |
