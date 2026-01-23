# Phase 0: Migration Success Criteria

## Overview

This document defines the acceptance gates, functional parity requirements, non-functional requirements, and operational constraints for the Rails to Spring Boot migration of Redmine.

## 1. Functional Parity Definition

### 1.1 In Scope (Must Have)

The following functionality MUST be replicated with full parity in the Spring Boot implementation:

#### Core Project Management
- Project CRUD operations (create, read, update, delete)
- Project hierarchy (parent/child relationships)
- Project archiving and reopening
- Project copying with configurable options
- Project membership management
- Project module enable/disable
- Project settings configuration

#### Issue Tracking
- Issue CRUD operations
- Issue hierarchy (parent/child via nested sets)
- Issue relations (blocks, blocked by, duplicates, etc.)
- Workflow transitions per tracker/role
- Bulk issue operations (edit, move, copy, delete)
- Issue watching and notifications
- Issue history (journals) with field-level change tracking
- Issue context menus

#### Time Tracking
- Time entry CRUD operations
- Time entry bulk operations
- Time reports with grouping and filtering
- Time entry import from CSV

#### User Management
- User CRUD operations
- User authentication (local database)
- Password management (change, reset, expiration)
- Two-factor authentication (TOTP)
- API key authentication
- User groups
- User preferences

#### Role and Permission System
- Role definition with granular permissions
- Project-level role assignment
- Permission checking across all operations
- Built-in roles (Anonymous, Non-member)

#### Query System
- Saved queries for issues
- Saved queries for time entries
- Query filters with all operators
- Query grouping and sorting
- Query visibility (private, roles, public)
- Query export (CSV, PDF, Atom)

#### Wiki System
- Wiki page CRUD
- Wiki page hierarchy
- Wiki versioning and history
- Wiki diff and annotate
- Wiki export (HTML)
- Wiki text formatting (CommonMark)

#### Attachments
- File upload to all supported entities
- File download with proper MIME types
- Thumbnail generation for images
- Bulk attachment download

#### Notifications
- Email notifications for all events
- Configurable notification preferences
- Webhook delivery for configured events

#### REST API
- Full REST API parity for all resources
- JSON and XML response formats
- API key authentication
- OAuth2 authentication
- Pagination support

#### Administration
- Application settings management
- Tracker configuration
- Issue status configuration
- Workflow configuration
- Custom field management
- Enumeration management (priorities, activities, categories)

### 1.2 In Scope (Should Have)

The following functionality SHOULD be replicated but may have simplified implementations:

#### Repository Integration
- Git repository browsing
- Subversion repository browsing
- Commit-to-issue linking
- Changeset viewing and diff

#### Communication Features
- News posting and viewing
- Forum boards and messages
- Comments on news

#### Document Management
- Document upload and categorization
- Document listing and download

#### Import/Export
- Issue import from CSV
- User import from CSV

#### Views
- Gantt chart visualization
- Calendar view
- Activity feed

### 1.3 Out of Scope (Initial Migration)

The following functionality is explicitly OUT OF SCOPE for the initial migration:

#### Legacy SCM Systems
- CVS repository integration
- Bazaar repository integration
- Mercurial repository integration
- Filesystem repository integration

#### Plugin System
- Plugin loading and registration
- Plugin hooks and extensions
- Third-party plugin compatibility

#### Legacy Features
- Textile text formatting (CommonMark only)
- LDAP authentication (defer to Phase 2+)
- Email receiving (IMAP/POP3 inbound)

#### Migration Tools
- Mantis migration
- Trac migration

#### Advanced Features
- Project copying with all associations
- Issue move across projects (complex workflow)
- Custom field format: User, Version (complex lookups)

### 1.4 Parity Verification Checklist

For each migrated feature, verify:

- [ ] All CRUD operations function correctly
- [ ] Validation rules match Rails implementation
- [ ] Authorization checks are equivalent
- [ ] API responses match format and content
- [ ] Error messages are consistent
- [ ] Pagination behavior matches
- [ ] Sorting behavior matches
- [ ] Filtering behavior matches

## 2. Non-Functional Requirements

### 2.1 Performance Requirements

| Metric | Requirement | Measurement Method |
|--------|-------------|-------------------|
| API Response Time (P50) | < 100ms | Load testing with representative queries |
| API Response Time (P95) | < 500ms | Load testing with representative queries |
| API Response Time (P99) | < 1000ms | Load testing with representative queries |
| Page Load Time (P50) | < 200ms | Browser performance testing |
| Issue List (1000 items) | < 500ms | Query performance testing |
| Time Report (1 year) | < 2000ms | Report generation testing |
| Concurrent Users | 100+ | Load testing with realistic scenarios |
| Database Queries per Request | < 20 (avg) | Query logging and analysis |

### 2.2 Latency Requirements

| Operation | Maximum Latency | Notes |
|-----------|-----------------|-------|
| Authentication | 200ms | Including token validation |
| Issue Create | 300ms | Including notifications queuing |
| Issue Update | 300ms | Including journal creation |
| Time Entry Create | 200ms | Simple operation |
| File Upload (10MB) | 5000ms | Depends on storage backend |
| Search Query | 500ms | Full-text search |
| Report Generation | 3000ms | Complex aggregations |

### 2.3 Throughput Requirements

| Metric | Requirement |
|--------|-------------|
| Requests per Second | 500+ sustained |
| Concurrent Connections | 1000+ |
| Background Job Processing | 100 jobs/minute |
| Email Delivery | 1000 emails/hour |
| Webhook Delivery | 100 webhooks/minute |

### 2.4 Reliability Requirements

| Metric | Requirement |
|--------|-------------|
| Availability | 99.9% uptime |
| Error Rate | < 0.1% of requests |
| Data Durability | No data loss on failure |
| Recovery Time Objective (RTO) | < 1 hour |
| Recovery Point Objective (RPO) | < 5 minutes |

### 2.5 Scalability Requirements

| Dimension | Requirement |
|-----------|-------------|
| Horizontal Scaling | Support 2-10 application instances |
| Database Connections | Pool size 20-100 per instance |
| Session Storage | Externalized (Redis/database) |
| File Storage | S3-compatible object storage |
| Cache | Distributed cache (Redis) |

### 2.6 Security Requirements

| Requirement | Implementation |
|-------------|----------------|
| Authentication | Spring Security with multiple providers |
| Authorization | Role-based access control (RBAC) |
| Password Storage | BCrypt with configurable rounds |
| Session Management | Secure, HTTP-only cookies |
| CSRF Protection | Spring Security CSRF tokens |
| API Authentication | API keys, OAuth2, HTTP Basic |
| TLS | Required for production |
| Input Validation | Bean Validation (JSR-380) |
| SQL Injection | Parameterized queries only |
| XSS Prevention | Output encoding, CSP headers |

### 2.7 Observability Requirements

| Requirement | Implementation |
|-------------|----------------|
| Logging | Structured JSON logging (Logback) |
| Metrics | Micrometer with Prometheus export |
| Tracing | OpenTelemetry integration |
| Health Checks | Spring Actuator endpoints |
| Alerting | Configurable thresholds |

## 3. Data Migration Requirements

### 3.1 Data Integrity

- All existing data must be migrated without loss
- Foreign key relationships must be preserved
- Nested set columns (lft, rgt, root_id) must be recalculated or preserved
- Timestamps must be preserved exactly
- File attachments must be accessible after migration

### 3.2 Data Validation

Post-migration validation queries:

```sql
-- Verify record counts match
SELECT 'issues' as table_name, COUNT(*) FROM issues
UNION ALL SELECT 'projects', COUNT(*) FROM projects
UNION ALL SELECT 'users', COUNT(*) FROM users
-- ... for all tables

-- Verify foreign key integrity
SELECT COUNT(*) FROM issues WHERE project_id NOT IN (SELECT id FROM projects);
SELECT COUNT(*) FROM issues WHERE author_id NOT IN (SELECT id FROM users);
-- ... for all relationships

-- Verify nested set integrity
SELECT COUNT(*) FROM issues WHERE lft >= rgt;
SELECT COUNT(*) FROM issues WHERE parent_id IS NOT NULL 
  AND parent_id NOT IN (SELECT id FROM issues);
```

### 3.3 Migration Strategy

| Phase | Approach | Downtime |
|-------|----------|----------|
| Schema Migration | Flyway scripts | None (additive) |
| Data Migration | Batch ETL process | Maintenance window |
| Cutover | DNS/load balancer switch | < 5 minutes |
| Rollback | Reverse DNS/LB | < 5 minutes |

## 4. Rollback and Operational Constraints

### 4.1 Rollback Requirements

| Scenario | Rollback Procedure | Maximum Time |
|----------|-------------------|--------------|
| Failed Deployment | Revert to previous version | 5 minutes |
| Data Corruption | Restore from backup | 1 hour |
| Performance Degradation | Traffic shift to Rails | 5 minutes |
| Security Incident | Immediate rollback | 5 minutes |

### 4.2 Coexistence Period

During the strangler fig migration, both systems must coexist:

- Shared database with compatible schema
- Session sharing or SSO between systems
- Consistent URL structure for gradual routing
- Feature flags for traffic splitting

### 4.3 Operational Constraints

| Constraint | Requirement |
|------------|-------------|
| Deployment | Zero-downtime deployments |
| Configuration | Externalized (environment variables, config server) |
| Secrets | Vault or cloud secrets manager |
| Database Migrations | Forward-compatible only |
| API Versioning | Backward compatible changes |

### 4.4 Monitoring During Migration

| Metric | Alert Threshold |
|--------|-----------------|
| Error Rate Increase | > 1% above baseline |
| Latency Increase | > 50% above baseline |
| Database Connection Errors | Any |
| Memory Usage | > 85% |
| CPU Usage | > 80% sustained |

## 5. Acceptance Gates

### 5.1 Phase Gate: Development Complete

- [ ] All in-scope features implemented
- [ ] Unit test coverage > 80%
- [ ] Integration test coverage > 70%
- [ ] API contract tests passing
- [ ] No critical or high severity bugs
- [ ] Code review completed
- [ ] Security review completed

### 5.2 Phase Gate: Staging Validation

- [ ] All functional tests passing
- [ ] Performance tests meeting requirements
- [ ] Data migration tested with production-like data
- [ ] Rollback procedure tested
- [ ] Monitoring and alerting configured
- [ ] Documentation complete

### 5.3 Phase Gate: Production Ready

- [ ] Staging validation complete
- [ ] Load testing at 2x expected traffic
- [ ] Chaos engineering tests passed
- [ ] Runbook documented
- [ ] On-call team trained
- [ ] Stakeholder sign-off obtained

### 5.4 Phase Gate: Migration Complete

- [ ] All traffic migrated to Spring Boot
- [ ] Rails application decommissioned
- [ ] Data verified post-migration
- [ ] Performance baseline established
- [ ] No rollback required for 2 weeks
- [ ] Post-migration review completed

## 6. Risk Mitigation

### 6.1 Technical Risks

| Risk | Mitigation |
|------|------------|
| Data loss during migration | Comprehensive backup, validation scripts |
| Performance regression | Load testing, gradual traffic shift |
| Feature parity gaps | Detailed acceptance testing |
| Integration failures | Contract testing, staging environment |

### 6.2 Operational Risks

| Risk | Mitigation |
|------|------------|
| Extended downtime | Zero-downtime deployment strategy |
| Team unfamiliarity | Training, documentation, pair programming |
| Vendor lock-in | Cloud-agnostic design patterns |

### 6.3 Business Risks

| Risk | Mitigation |
|------|------------|
| User disruption | Gradual rollout, feature flags |
| Timeline overrun | Phased delivery, MVP scope |
| Budget overrun | Regular progress reviews |

## 7. Success Metrics

### 7.1 Technical Metrics

| Metric | Target | Measurement |
|--------|--------|-------------|
| Test Coverage | > 80% | JaCoCo reports |
| Code Quality | A rating | SonarQube analysis |
| Technical Debt | < 5 days | SonarQube analysis |
| Dependency Vulnerabilities | 0 critical | OWASP Dependency Check |

### 7.2 Operational Metrics

| Metric | Target | Measurement |
|--------|--------|-------------|
| Deployment Frequency | Daily capable | CI/CD pipeline |
| Lead Time for Changes | < 1 day | Commit to production |
| Mean Time to Recovery | < 1 hour | Incident tracking |
| Change Failure Rate | < 5% | Deployment tracking |

### 7.3 Business Metrics

| Metric | Target | Measurement |
|--------|--------|-------------|
| User Satisfaction | No degradation | User feedback |
| Feature Adoption | Maintained | Usage analytics |
| Support Tickets | No increase | Ticket tracking |
