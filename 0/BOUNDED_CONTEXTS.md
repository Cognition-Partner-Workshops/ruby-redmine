# Phase 0: Bounded Contexts and Dependency Map

## Overview

This document identifies candidate bounded contexts for the Redmine application, maps dependencies between them, highlights cross-cutting concerns, and identifies high-risk entanglements and potential "seam" candidates for the strangler fig migration pattern.

## 1. Candidate Bounded Contexts

Based on domain analysis, Redmine can be decomposed into the following bounded contexts:

### 1.1 Project Management Context

**Core Responsibility:** Project hierarchy, membership, and configuration

**Entities:**
- Project (aggregate root)
- Member
- MemberRole
- EnabledModule
- Version (milestone)

**Key Operations:**
- Create/archive/copy projects
- Manage project hierarchy (parent/child)
- Configure project modules
- Manage project membership

**Database Tables:**
- projects
- members
- member_roles
- enabled_modules
- versions
- projects_trackers

**External Dependencies:**
- Identity Context (users, groups, roles)
- All other contexts depend on this

### 1.2 Issue Tracking Context

**Core Responsibility:** Issue lifecycle, workflow, and relations

**Entities:**
- Issue (aggregate root)
- IssueStatus
- Tracker
- IssuePriority
- IssueCategory
- IssueRelation
- Journal (change history)
- JournalDetail

**Key Operations:**
- Create/update/delete issues
- Workflow transitions
- Bulk operations
- Issue hierarchy (parent/child)
- Issue relations (blocks, duplicates, etc.)

**Database Tables:**
- issues
- issue_statuses
- trackers
- issue_categories
- issue_relations
- journals
- journal_details
- enumerations (priorities)

**External Dependencies:**
- Project Management Context
- Identity Context
- Custom Fields Context
- Time Tracking Context (optional)

### 1.3 Time Tracking Context

**Core Responsibility:** Time entry logging and reporting

**Entities:**
- TimeEntry (aggregate root)
- TimeEntryActivity

**Key Operations:**
- Log time entries
- Bulk time entry operations
- Time reports and aggregations

**Database Tables:**
- time_entries
- enumerations (activities)

**External Dependencies:**
- Project Management Context
- Issue Tracking Context (optional issue link)
- Identity Context

### 1.4 Wiki Context

**Core Responsibility:** Wiki documentation system

**Entities:**
- Wiki (aggregate root per project)
- WikiPage
- WikiContent
- WikiContentVersion
- WikiRedirect

**Key Operations:**
- Create/edit wiki pages
- Version history and diff
- Page hierarchy
- Export wiki

**Database Tables:**
- wikis
- wiki_pages
- wiki_contents
- wiki_content_versions
- wiki_redirects

**External Dependencies:**
- Project Management Context
- Identity Context
- Attachment Context

### 1.5 Repository Context

**Core Responsibility:** Source code management integration

**Entities:**
- Repository (aggregate root)
- Changeset
- Change

**Key Operations:**
- Browse repository
- View revisions and diffs
- Link commits to issues
- Fetch changesets

**Database Tables:**
- repositories
- changesets
- changes
- changeset_parents
- changesets_issues

**External Dependencies:**
- Project Management Context
- Issue Tracking Context (commit-issue linking)
- Identity Context
- External SCM systems (Git, SVN, etc.)

### 1.6 Identity Context

**Core Responsibility:** Users, groups, authentication, and authorization

**Entities:**
- User (aggregate root)
- Group
- Role
- Token
- AuthSource
- EmailAddress
- UserPreference

**Key Operations:**
- User registration and authentication
- Two-factor authentication
- Password management
- Role and permission management
- Group membership

**Database Tables:**
- users
- groups_users
- roles
- tokens
- auth_sources
- email_addresses
- user_preferences

**External Dependencies:**
- External LDAP (optional)
- OAuth2 providers (optional)

### 1.7 Communication Context

**Core Responsibility:** News, forums, and notifications

**Entities:**
- News (aggregate root)
- Board
- Message
- Comment
- Watcher

**Key Operations:**
- Post news and comments
- Forum discussions
- Watch/unwatch items
- Email notifications

**Database Tables:**
- news
- boards
- messages
- comments
- watchers

**External Dependencies:**
- Project Management Context
- Identity Context
- Notification Context

### 1.8 Document Context

**Core Responsibility:** Document management

**Entities:**
- Document (aggregate root)
- DocumentCategory

**Key Operations:**
- Upload/manage documents
- Categorize documents

**Database Tables:**
- documents
- enumerations (document categories)

**External Dependencies:**
- Project Management Context
- Attachment Context

### 1.9 Custom Fields Context

**Core Responsibility:** User-defined field system

**Entities:**
- CustomField (aggregate root)
- CustomValue
- CustomFieldEnumeration

**Key Operations:**
- Define custom fields
- Assign fields to trackers/projects
- Store and retrieve custom values

**Database Tables:**
- custom_fields
- custom_values
- custom_field_enumerations
- custom_fields_projects
- custom_fields_trackers
- custom_fields_roles

**External Dependencies:**
- All contexts that support custom fields

### 1.10 Workflow Context

**Core Responsibility:** Issue workflow configuration

**Entities:**
- WorkflowTransition
- WorkflowPermission
- WorkflowRule

**Key Operations:**
- Define status transitions per tracker/role
- Configure field permissions per status

**Database Tables:**
- workflows

**External Dependencies:**
- Issue Tracking Context
- Identity Context (roles)

### 1.11 Attachment Context

**Core Responsibility:** File attachment management

**Entities:**
- Attachment (aggregate root)

**Key Operations:**
- Upload files
- Download files
- Generate thumbnails
- Bulk download

**Database Tables:**
- attachments

**External Dependencies:**
- All contexts that support attachments
- File storage system

### 1.12 Search and Query Context

**Core Responsibility:** Saved queries and global search

**Entities:**
- Query (IssueQuery, TimeEntryQuery, ProjectQuery)

**Key Operations:**
- Save/load queries
- Execute searches
- Export results

**Database Tables:**
- queries
- queries_roles

**External Dependencies:**
- Issue Tracking Context
- Time Tracking Context
- Project Management Context

### 1.13 Notification Context

**Core Responsibility:** Email and webhook notifications

**Entities:**
- Webhook
- WebhookPayload (transient)

**Key Operations:**
- Send email notifications
- Trigger webhooks
- Process inbound emails

**Database Tables:**
- webhooks
- projects_webhooks

**External Dependencies:**
- All contexts that generate events
- External email/webhook endpoints

### 1.14 Administration Context

**Core Responsibility:** System configuration and administration

**Entities:**
- Setting
- Enumeration (base values)

**Key Operations:**
- Configure application settings
- Manage enumerations
- Plugin management

**Database Tables:**
- settings
- enumerations

**External Dependencies:**
- All contexts (configuration affects all)

## 2. Context Dependency Map

```
                    ┌─────────────────────┐
                    │  Administration     │
                    │     Context         │
                    └─────────┬───────────┘
                              │ (settings affect all)
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│                                                                 │
│  ┌─────────────┐     ┌─────────────┐     ┌─────────────┐       │
│  │  Identity   │◄────│   Project   │────►│  Workflow   │       │
│  │   Context   │     │ Management  │     │   Context   │       │
│  └──────┬──────┘     └──────┬──────┘     └─────────────┘       │
│         │                   │                                   │
│         │    ┌──────────────┼──────────────┐                   │
│         │    │              │              │                   │
│         ▼    ▼              ▼              ▼                   │
│  ┌─────────────┐     ┌─────────────┐     ┌─────────────┐       │
│  │   Issue     │────►│    Time     │     │    Wiki     │       │
│  │  Tracking   │     │  Tracking   │     │   Context   │       │
│  └──────┬──────┘     └─────────────┘     └─────────────┘       │
│         │                                                       │
│         │            ┌─────────────┐     ┌─────────────┐       │
│         └───────────►│ Repository  │     │Communication│       │
│                      │   Context   │     │   Context   │       │
│                      └─────────────┘     └─────────────┘       │
│                                                                 │
│  Cross-cutting: Custom Fields, Attachments, Search, Notifications│
└─────────────────────────────────────────────────────────────────┘
```

## 3. Cross-Cutting Concerns

### 3.1 Authentication and Authorization

**Scope:** All controllers and API endpoints

**Implementation:**
- `ApplicationController#find_current_user` - Session, API key, OAuth, HTTP Basic
- `ApplicationController#authorize` - Permission checking
- `User#allowed_to?` - Permission evaluation
- `Redmine::AccessControl` - Permission registry

**Migration Impact:** HIGH
- Must be implemented early as foundation
- All other contexts depend on this
- Consider Spring Security for Java equivalent

### 3.2 Permissions System

**Scope:** All user actions

**Implementation:**
- Role-based permissions stored in `roles.permissions`
- Project module toggles in `enabled_modules`
- Permission checks via `User#allowed_to?`

**Migration Impact:** HIGH
- Complex permission model with project/global scopes
- Permissions tied to project modules
- Need equivalent in Spring Security

### 3.3 Notifications

**Scope:** Issues, wiki, news, forums, documents

**Implementation:**
- `Mailer` class with 20+ notification types
- `Watcher` model for subscriptions
- `Webhook` for external integrations
- ActionMailer with async delivery

**Migration Impact:** MEDIUM
- Can be extracted as separate service
- Consider event-driven architecture

### 3.4 Attachments

**Scope:** Issues, wiki, documents, news, messages, versions, projects

**Implementation:**
- Polymorphic `Attachment` model
- `Redmine::Acts::Attachable` concern
- File storage on local filesystem
- Thumbnail generation via MiniMagick

**Migration Impact:** MEDIUM
- Polymorphic design needs careful mapping
- Consider S3-compatible storage for Java

### 3.5 Custom Fields

**Scope:** Issues, projects, users, time entries, versions, documents, groups

**Implementation:**
- STI-based `CustomField` hierarchy
- `CustomValue` for storing values
- `Redmine::FieldFormat` for type handling
- Dynamic form generation

**Migration Impact:** HIGH
- Complex type system with 15+ field formats
- Affects multiple contexts
- Consider separate microservice

### 3.6 Activity Feed

**Scope:** All trackable entities

**Implementation:**
- `Redmine::Activity` module
- `acts_as_activity_provider` concern
- Aggregates events from multiple sources

**Migration Impact:** LOW
- Read-only aggregation
- Can be rebuilt from event sources

### 3.7 Text Formatting

**Scope:** All text fields with wiki markup

**Implementation:**
- `Redmine::WikiFormatting` module
- Textile (RedCloth3) and Markdown (CommonMark)
- Macro system for dynamic content
- Syntax highlighting (Rouge)

**Migration Impact:** MEDIUM
- Need equivalent Java libraries
- Consider CommonMark-java for Markdown

### 3.8 Internationalization

**Scope:** All user-facing text

**Implementation:**
- Rails I18n with 20+ locales
- `Redmine::I18n` helper module
- Date/time/number formatting per locale

**Migration Impact:** LOW
- Standard i18n patterns
- Spring MessageSource equivalent

### 3.9 Audit Trail (Journals)

**Scope:** Issues (primary), potentially extensible

**Implementation:**
- `Journal` model for change records
- `JournalDetail` for field-level changes
- `acts_as_journalized` concern

**Migration Impact:** MEDIUM
- Important for compliance
- Consider event sourcing pattern

### 3.10 Plugin/Hook System

**Scope:** Entire application

**Implementation:**
- `Redmine::Plugin` registration
- `Redmine::Hook` for extension points
- View and controller hooks

**Migration Impact:** HIGH (if plugins in use)
- Need to identify active plugins
- May require custom extension mechanism

## 4. High-Risk Entanglements

### 4.1 Issue-Everything Coupling

**Risk Level:** HIGH

**Description:** The Issue model is coupled to nearly every other context:
- Projects (required)
- Users (author, assignee)
- Trackers, Statuses, Priorities (required)
- Categories, Versions (optional)
- Custom fields
- Attachments
- Watchers
- Time entries
- Relations
- Changesets (repository)
- Journals

**Mitigation:**
- Extract Issue Tracking as core context
- Define clear API boundaries
- Use events for loose coupling

### 4.2 Project Hierarchy Complexity

**Risk Level:** MEDIUM

**Description:** Projects use nested sets (lft/rgt) for hierarchy:
- Membership inheritance
- Version sharing across hierarchy
- Subproject issue visibility
- Module inheritance

**Mitigation:**
- Carefully model hierarchy in Java
- Consider adjacency list with materialized path
- Test hierarchy operations thoroughly

### 4.3 Custom Fields Polymorphism

**Risk Level:** HIGH

**Description:** Custom fields span multiple entity types:
- 10+ customizable entity types
- 15+ field format types
- Complex visibility rules
- Dynamic form generation

**Mitigation:**
- Consider separate Custom Fields service
- Define clear extension points
- May need to simplify for initial migration

### 4.4 Workflow State Machine

**Risk Level:** MEDIUM

**Description:** Issue workflow is complex:
- Status transitions per tracker/role
- Field permissions per status
- Author/assignee special rules
- Validation depends on workflow

**Mitigation:**
- Use state machine library (Spring Statemachine)
- Extract workflow rules to configuration
- Comprehensive testing required

### 4.5 Repository SCM Adapters

**Risk Level:** MEDIUM

**Description:** Multiple SCM systems with different behaviors:
- 6 adapter implementations
- Shell command execution
- Encoding handling
- Changeset parsing

**Mitigation:**
- Consider JGit for Git (native Java)
- Evaluate SVNKit for Subversion
- May defer non-Git SCMs to later phases

## 5. Seam Candidates for Strangler Migration

### 5.1 Time Tracking (RECOMMENDED FIRST)

**Seam Quality:** EXCELLENT

**Rationale:**
- Well-bounded context with clear API
- Limited dependencies (Project, User, Issue optional)
- Self-contained data model
- Clear REST API surface
- Low coupling to other contexts

**API Surface:**
- `GET /time_entries` - List entries
- `POST /time_entries` - Create entry
- `GET /time_entries/:id` - Show entry
- `PUT /time_entries/:id` - Update entry
- `DELETE /time_entries/:id` - Delete entry
- `GET /time_entries/report` - Generate report

**Tables to Migrate:**
- time_entries
- enumerations (where type = 'TimeEntryActivity')

### 5.2 Wiki System

**Seam Quality:** GOOD

**Rationale:**
- Isolated content management
- Clear project boundary
- Minimal external dependencies
- Well-defined versioning model

**Challenges:**
- Text formatting (Textile/Markdown)
- Attachment integration
- Cross-references to issues

### 5.3 Document Management

**Seam Quality:** GOOD

**Rationale:**
- Simple CRUD operations
- Limited scope
- Clear attachment integration

**Challenges:**
- Attachment polymorphism
- Category management

### 5.4 News and Forums

**Seam Quality:** MODERATE

**Rationale:**
- Communication features are somewhat isolated
- Clear project boundary

**Challenges:**
- Notification integration
- Watcher system coupling

### 5.5 Repository Integration

**Seam Quality:** MODERATE

**Rationale:**
- External system integration
- Could be separate service

**Challenges:**
- Issue linking
- Multiple SCM adapters
- Shell command execution

## 6. Recommended Context Migration Order

Based on coupling analysis and seam quality:

| Phase | Context | Rationale |
|-------|---------|-----------|
| 1 | Identity (Auth only) | Foundation for all other contexts |
| 2 | Time Tracking | Best seam, low risk, high value |
| 3 | Project Management (read) | Required by most contexts |
| 4 | Wiki | Isolated, clear boundaries |
| 5 | Documents | Simple, builds on attachments |
| 6 | News/Forums | Communication features |
| 7 | Issue Tracking | Core but complex, needs foundation |
| 8 | Repository | External integration |
| 9 | Custom Fields | Cross-cutting, complex |
| 10 | Administration | Final configuration |

## 7. Uncertainties Requiring Investigation

1. **Plugin Usage:** Need to audit which plugins are deployed and their coupling to core.

2. **Custom Field Complexity:** Actual usage patterns of custom fields may simplify or complicate migration.

3. **Workflow Complexity:** Real-world workflow configurations may reveal additional constraints.

4. **SCM Usage:** Which SCM systems are actually in use affects Repository context scope.

5. **Integration Points:** External systems consuming Redmine API need to be catalogued.
