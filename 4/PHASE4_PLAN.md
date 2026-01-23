# Phase 4: Migration Execution Plan

## Overview

Phase 4 executes the incremental migration from Rails to Spring Boot using the strangler fig pattern. Work is organized into three ordered waves, with strict entry/exit gates enforced at each stage.

## Wave Structure

| Wave | Focus | Parallelism | Dependencies |
|------|-------|-------------|--------------|
| Wave 1 | Unlockers (shared services) | High - all unlockers can run in parallel | None |
| Wave 2 | Core Business Domains | Medium - some slices depend on unlockers | Wave 1 complete |
| Wave 3 | Edge Features | High - independent features | Wave 2 complete |

---

## Wave 1: Unlockers (Foundational Shared Capabilities)

**Purpose:** Reduce friction and duplication for all downstream domain migrations by establishing shared services and adapters.

### Unlocker Work Items

| ID | Unlocker | Priority | Description |
|----|----------|----------|-------------|
| U-1 | Auth/Identity Adapter | Critical | Session validation, API key auth, user context propagation |
| U-2 | Permissions Service | Critical | Role-based permission evaluation, project-scoped authorization |
| U-3 | Error Mapping Utilities | High | Standardized error responses matching Rails format |
| U-4 | Notification Adapter | Medium | Email notification bridge, webhook event publishing |
| U-5 | Attachment Service | Medium | File upload/download, thumbnail generation |
| U-6 | Audit/Logging Service | Medium | Structured logging, correlation ID propagation |

### Wave 1 Entry Gates

- [x] Phase 2 Spring Boot landing zone deployed
- [x] Phase 3 Rails seams and feature flags implemented
- [x] Database connectivity verified
- [x] CI/CD pipeline operational

### Wave 1 Exit Gates

- [ ] All unlockers have interface definitions and Spring implementations
- [ ] Contract tests pass for each unlocker
- [ ] At least one domain slice (Time Tracking) can consume unlockers without bespoke glue
- [ ] Unlockers are documented in UNLOCKERS_INDEX.md
- [ ] No domain logic depends on ad-hoc integrations

---

## Wave 2: Core Business Domains (Vertical Slices)

**Purpose:** Migrate high-value, high-cohesion domains end-to-end as vertical slices.

### Domain Slice Work Items

| ID | Domain | Priority | Dependencies | Status |
|----|--------|----------|--------------|--------|
| D-1 | Time Tracking | Critical | U-1, U-2, U-3 | Ready for migration |
| D-2 | Project Management (Read) | High | U-1, U-2 | Pending Wave 1 |
| D-3 | Wiki System | Medium | U-1, U-2, U-5 | Pending Wave 1 |
| D-4 | Document Management | Medium | U-1, U-2, U-5 | Pending Wave 1 |

### Wave 2 Entry Gates (per slice)

- [ ] Required unlockers from Wave 1 complete
- [ ] Phase 1 contracts and golden master tests exist for slice
- [ ] Rails seam and routing exist for slice
- [ ] Feature flag configured for slice

### Wave 2 Exit Gates (per slice)

- [ ] Spring Boot implementation matches Phase 1 contracts
- [ ] Golden master equivalence achieved or approved deviations documented
- [ ] Canary routing works (5% -> 10% -> 25% -> 50% -> 100%)
- [ ] Rollback tested and verified
- [ ] Observability dashboards exist

### Wave 2 Global Exit Gates

- [ ] Core user flows fully handled by Spring Boot for migrated domains
- [ ] No new unlockers required for remaining domains

---

## Wave 3: Edge & Long-Tail Features

**Purpose:** Migrate or formally disposition low-frequency, high-variance features.

### Edge Feature Work Items

| ID | Feature | Disposition | Rationale |
|----|---------|-------------|-----------|
| E-1 | Time Reports & CSV Export | Migrate | High usage, clear boundaries |
| E-2 | Admin Settings | Defer | Low frequency, high complexity |
| E-3 | Repository Integration | Defer | External SCM coupling, low priority |
| E-4 | News/Forums | Defer | Notification coupling, low usage |
| E-5 | Custom Fields | Defer | Cross-cutting complexity |

### Wave 3 Entry Gates

- [ ] Wave 2 core domains migrated
- [ ] Edge feature disposition approved

### Wave 3 Exit Gates

- [ ] No edge feature destabilizes core paths
- [ ] Feature parity achieved for in-scope edges
- [ ] Deferred features documented in EDGE_FEATURES_DECISIONS.md

---

## Migration Sequence

```
Week 1-2: Wave 1 Unlockers (parallel execution)
├── U-1: Auth/Identity Adapter
├── U-2: Permissions Service
├── U-3: Error Mapping Utilities
├── U-4: Notification Adapter
├── U-5: Attachment Service
└── U-6: Audit/Logging Service

Week 3-4: Wave 2 Domain Slices (sequential with overlap)
├── D-1: Time Tracking (shadow mode -> canary -> full)
├── D-2: Project Management (read operations)
├── D-3: Wiki System
└── D-4: Document Management

Week 5-6: Wave 3 Edge Features
├── E-1: Time Reports & CSV Export
└── Disposition documentation for deferred features
```

---

## Rollout Strategy Per Slice

Each domain slice follows this rollout sequence:

### Phase A: Shadow Mode (24-48 hours)
- Route all traffic to Rails
- Mirror requests to Spring Boot
- Compare responses, log differences
- Target: < 1% mismatch rate

### Phase B: Canary Release (5-7 days)
| Stage | Traffic % | Duration | Success Criteria |
|-------|-----------|----------|------------------|
| 1 | 5% | 24 hours | Error rate < 0.1%, P95 < 200ms |
| 2 | 10% | 24 hours | Error rate < 0.1%, P95 < 200ms |
| 3 | 25% | 24 hours | Error rate < 0.1%, P95 < 200ms |
| 4 | 50% | 48 hours | Error rate < 0.1%, P95 < 200ms |
| 5 | 100% | 2 weeks | Error rate < 0.1%, P95 < 200ms |

### Phase C: Full Migration
- 100% traffic on Spring Boot
- Monitor for 2 weeks
- Rails code becomes dormant

---

## Sub-Agent Spawning Plan

### Wave 1 Sub-Agents (Parallel)

All Wave 1 unlockers can be developed in parallel as they have no interdependencies.

| Sub-Agent | Scope | Artifacts Required |
|-----------|-------|-------------------|
| Unlocker-Auth | U-1: Auth/Identity | Interface, Spring impl, contract tests |
| Unlocker-Permissions | U-2: Permissions | Interface, Spring impl, contract tests |
| Unlocker-Errors | U-3: Error Mapping | Utilities, response formatters |
| Unlocker-Notifications | U-4: Notifications | Webhook service, email bridge |
| Unlocker-Attachments | U-5: Attachments | File service, storage adapter |
| Unlocker-Audit | U-6: Audit/Logging | Logging service, correlation propagation |

### Wave 2 Sub-Agents (Sequential with Dependencies)

| Sub-Agent | Scope | Prerequisites |
|-----------|-------|---------------|
| Domain-TimeTracking | D-1: Full migration | U-1, U-2, U-3 complete |
| Domain-Projects | D-2: Read operations | U-1, U-2 complete |
| Domain-Wiki | D-3: Wiki system | U-1, U-2, U-5 complete |
| Domain-Documents | D-4: Documents | U-1, U-2, U-5 complete |

---

## Success Criteria for Phase 4

- [ ] All Wave 1 unlockers operational and documented
- [ ] Time Tracking fully migrated with 100% traffic on Spring Boot
- [ ] At least 2 additional domain slices migrated
- [ ] All edge features dispositioned (migrate/defer/retain)
- [ ] Zero production incidents during migration
- [ ] Rollback procedures tested and verified
- [ ] System ready for Phase 5 hardening

---

## Related Documents

| Document | Purpose |
|----------|---------|
| `4/UNLOCKERS_INDEX.md` | Available shared services catalog |
| `4/DOMAIN_MIGRATION_STATUS.md` | Per-slice status and gates |
| `4/EDGE_FEATURES_DECISIONS.md` | Edge feature dispositions |
| `4/PHASE4_SUMMARY.md` | Readiness for Phase 5 |
| `3/PHASE3_HANDOFF.md` | Rails seams and routing |
| `2/PHASE2_HANDOFF.md` | Spring Boot patterns |
| `1/PHASE1_HANDOFF.md` | Time Tracking specifications |
