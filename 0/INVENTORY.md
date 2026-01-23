# Phase 0: System Inventory

## Overview

Redmine is an open-source, web-based project management and issue tracking application built with Ruby on Rails 8.1. This document provides a comprehensive inventory of all subsystems, data stores, infrastructure dependencies, and runtime processes.

## 1. Key Subsystems

### 1.1 Controllers (55 total)

The application follows a traditional Rails MVC architecture with controllers organized by domain:

**Core Project Management**
- `ProjectsController` - Project CRUD, archiving, copying, bookmarking
- `IssuesController` - Issue CRUD, bulk operations, context menus
- `VersionsController` - Milestone/release management
- `IssueCategoriesController` - Issue categorization
- `IssueRelationsController` - Issue dependencies and relations
- `IssueStatusesController` - Workflow status management
- `TrackersController` - Issue type configuration

**Time Tracking**
- `TimelogController` - Time entry CRUD, bulk operations, reporting

**Wiki and Documentation**
- `WikiController` - Wiki page CRUD, history, diff, export
- `WikisController` - Wiki settings and destruction
- `DocumentsController` - Document management
- `FilesController` - File attachments per project

**Repository Integration**
- `RepositoriesController` - SCM browsing, revisions, diffs, annotations

**Communication**
- `NewsController` - Project news/announcements
- `BoardsController` - Forum board management
- `MessagesController` - Forum message threads
- `CommentsController` - News comments

**User and Authentication**
- `AccountController` - Login, logout, registration, password recovery, 2FA
- `UsersController` - User CRUD, bulk operations
- `GroupsController` - Group management
- `MyController` - User profile and preferences
- `TwofaController` - Two-factor authentication setup
- `TwofaBackupCodesController` - 2FA backup codes
- `OAuth2ApplicationsController` - OAuth2 application management

**Administration**
- `AdminController` - Admin dashboard, plugins, system info
- `SettingsController` - Application settings
- `RolesController` - Role and permission management
- `WorkflowsController` - Issue workflow configuration
- `CustomFieldsController` - Custom field definitions
- `EnumerationsController` - Enumeration values (priorities, activities)
- `AuthSourcesController` - LDAP authentication sources

**Search and Queries**
- `SearchController` - Global search
- `QueriesController` - Saved query management
- `ReportsController` - Issue reports

**Utilities**
- `AttachmentsController` - File upload/download
- `ActivitiesController` - Activity feed
- `CalendarsController` - Calendar view
- `GanttsController` - Gantt chart view
- `WatchersController` - Watch/unwatch functionality
- `ReactionsController` - Emoji reactions
- `WebhooksController` - Webhook configuration
- `ImportsController` - CSV import functionality
- `PreviewsController` - Markdown/Textile preview
- `ContextMenusController` - Right-click context menus
- `AutoCompletesController` - Autocomplete endpoints
- `JournalsController` - Issue history/changelog
- `MembersController` - Project membership
- `PrincipalMembershipsController` - User/group memberships
- `MailHandlerController` - Inbound email processing
- `SysController` - System API for repository management
- `HelpController` - Help pages
- `WelcomeController` - Landing page
- `SvgIconsController` - SVG icon serving (dev only)

### 1.2 Models (80+ total)

**Core Domain Models**
- `Project` - Hierarchical project container with nested set (lft/rgt)
- `Issue` - Core work item with nested set hierarchy
- `Tracker` - Issue type (Bug, Feature, Task)
- `IssueStatus` - Workflow states
- `IssuePriority` - Priority levels (enumeration)
- `IssueCategory` - Per-project categorization
- `IssueRelation` - Issue dependencies (blocks, duplicates, etc.)
- `Version` - Milestones/releases

**User and Authentication**
- `User` - User accounts with STI (User, AnonymousUser)
- `Principal` - Base class for User and Group
- `Group` - User groups with STI (Group, GroupBuiltin, GroupAnonymous, GroupNonMember)
- `Member` - Project membership join model
- `MemberRole` - Role assignment to members
- `Role` - Permission collections
- `Token` - Session, API, autologin, recovery tokens
- `AuthSource` - External auth base class
- `AuthSourceLdap` - LDAP authentication
- `EmailAddress` - User email addresses
- `UserPreference` - User settings

**Time Tracking**
- `TimeEntry` - Time log entries
- `TimeEntryActivity` - Activity types (enumeration)

**Wiki System**
- `Wiki` - Wiki container per project
- `WikiPage` - Wiki page with parent hierarchy
- `WikiContent` - Current wiki content
- `WikiContentVersion` - Wiki history
- `WikiRedirect` - Page redirects
- `WikiAnnotate` - Blame/annotate helper
- `WikiDiff` - Diff helper

**Repository Integration**
- `Repository` - Base repository with STI
- `Repository::Git` - Git adapter
- `Repository::Subversion` - SVN adapter
- `Repository::Mercurial` - Hg adapter
- `Repository::Cvs` - CVS adapter
- `Repository::Bazaar` - Bazaar adapter
- `Repository::Filesystem` - Local filesystem
- `Changeset` - Commit records
- `Change` - File changes per commit

**Communication**
- `News` - Project announcements
- `Board` - Forum boards
- `Message` - Forum messages with threading
- `Comment` - News comments
- `Document` - Project documents
- `DocumentCategory` - Document categorization

**Custom Fields System**
- `CustomField` - Field definition base with STI
- `IssueCustomField`, `ProjectCustomField`, `UserCustomField`, etc.
- `CustomValue` - Field values
- `CustomFieldValue` - Value wrapper
- `CustomFieldEnumeration` - List field options

**Query System**
- `Query` - Abstract query base
- `IssueQuery` - Issue filtering
- `TimeEntryQuery` - Time entry filtering
- `ProjectQuery` - Project filtering
- `ProjectAdminQuery` - Admin project listing
- `UserQuery` - User filtering

**Workflow System**
- `WorkflowTransition` - Status transitions per tracker/role
- `WorkflowPermission` - Field permissions per status
- `WorkflowRule` - Base workflow rule

**Notifications and Integrations**
- `Watcher` - Watch subscriptions
- `Reaction` - Emoji reactions
- `Webhook` - Outbound webhook configuration
- `WebhookPayload` - Webhook payload builder
- `Journal` - Change history
- `JournalDetail` - Individual field changes

**Import System**
- `Import` - Import job base
- `IssueImport`, `TimeEntryImport`, `UserImport`
- `ImportItem` - Individual import records

**Attachments**
- `Attachment` - File attachments (polymorphic)

**Settings and Configuration**
- `Setting` - Application settings
- `Enumeration` - Base for priority, activity, document category
- `EnabledModule` - Project module toggles

### 1.3 Background Jobs (4 total)

- `ApplicationJob` - Base job class
- `DestroyProjectJob` - Async project deletion
- `DestroyProjectsJob` - Bulk project deletion
- `WebhookJob` - Async webhook delivery

Note: Email delivery uses `Mailer::DeliveryJob` (ActionMailer::MailDeliveryJob subclass)

### 1.4 Mailer System

`Mailer` class (825 lines) handles all email notifications:
- Issue notifications (add, edit)
- Document notifications
- Attachment notifications
- News notifications
- Wiki notifications
- Forum message notifications
- Account lifecycle (registration, activation, password)
- Security notifications
- Reminder emails

### 1.5 Library Modules (lib/redmine/)

**Core Infrastructure**
- `access_control.rb` - Permission system
- `menu_manager.rb` - Menu configuration
- `plugin.rb` - Plugin framework
- `plugin_loader.rb` - Plugin loading
- `hook.rb` - Hook system for extensibility
- `configuration.rb` - YAML configuration
- `i18n.rb` - Internationalization
- `pagination.rb` - Pagination helpers

**Text Processing**
- `wiki_formatting/` - Textile and Markdown formatters
- `syntax_highlighting.rb` - Code highlighting (Rouge)
- `diff.rb`, `unified_diff.rb` - Diff utilities

**SCM Adapters**
- `scm/adapters/abstract_adapter.rb` - Base adapter
- `scm/adapters/git_adapter.rb` - Git integration
- `scm/adapters/subversion_adapter.rb` - SVN integration
- `scm/adapters/mercurial_adapter.rb` - Hg integration
- `scm/adapters/cvs_adapter.rb` - CVS integration
- `scm/adapters/bazaar_adapter.rb` - Bazaar integration
- `scm/adapters/filesystem_adapter.rb` - Local files

**Security**
- `twofa/` - Two-factor authentication (TOTP)
- `ciphering.rb` - Encryption utilities
- `sudo_mode.rb` - Admin confirmation mode
- `safe_attributes.rb` - Mass assignment protection

**Utilities**
- `nested_set/` - Hierarchical tree support
- `field_format.rb` - Custom field formats
- `search.rb` - Search functionality
- `activity/` - Activity feed
- `export/` - PDF export (RBPDF)
- `helpers/gantt.rb` - Gantt chart generation
- `thumbnail.rb` - Image thumbnails
- `mime_type.rb` - MIME type detection

### 1.6 Rake Tasks (lib/tasks/)

- `ci.rake` - CI test runner
- `email.rake` - Email testing and receiving
- `reminder.rake` - Issue reminder emails
- `load_default_data.rake` - Seed data
- `migrate_from_mantis.rake` - Mantis migration
- `migrate_from_trac.rake` - Trac migration
- `permissions.rake` - Permission listing
- `icons.rake` - SVG sprite generation
- `yardoc.rake` - Documentation generation

## 2. Data Stores and Infrastructure Dependencies

### 2.1 Primary Database

**Supported Databases:**
- PostgreSQL (pg gem ~> 1.6.2)
- MySQL/MariaDB (mysql2 gem ~> 0.5.0 or trilogy gem ~> 2.9.0)
- SQLite3 (sqlite3 gem ~> 2.7.4)
- SQL Server (tiny_tds + activerecord-sqlserver-adapter)

**Schema Statistics:**
- 45+ tables
- Key tables: issues, projects, users, time_entries, journals, attachments, wiki_pages, changesets

**Notable Schema Patterns:**
- Nested sets for hierarchies (issues.lft/rgt/root_id, projects.lft/rgt)
- STI (Single Table Inheritance) for users, repositories, custom_fields, workflows
- Polymorphic associations (attachments, custom_values, watchers, journals)
- Join tables for many-to-many (members, member_roles, groups_users)

### 2.2 File Storage

**Attachment Storage:**
- Default: Local filesystem (`files/` directory)
- Configurable via `config/configuration.yml`
- Files stored with disk_filename (UUID-based)
- Supports thumbnails via MiniMagick

### 2.3 External Integrations

**SCM Systems:**
- Git (via git CLI)
- Subversion (via svn CLI)
- Mercurial (via hg CLI)
- CVS (via cvs CLI)
- Bazaar (via bzr CLI)

**LDAP:**
- Optional LDAP authentication (net-ldap gem)
- Supports on-the-fly user creation

**OAuth2:**
- Doorkeeper gem for OAuth2 provider
- Supports authorization code flow with PKCE

**Email:**
- SMTP for outbound (ActionMailer)
- IMAP/POP3 for inbound (net-imap, net-pop gems)
- Roadie for CSS inlining

**Webhooks:**
- REST-client gem for outbound HTTP
- Configurable per-project or global

### 2.4 Caching

**Rails Cache:**
- Default: File-based caching
- Configurable via Rails cache_store
- Used for: formatted text, settings, permissions

**Session Storage:**
- Cookie-based sessions (default)
- Database sessions optional

## 3. Runtime Processes

### 3.1 Web Server

**Primary Process:**
- Rails 8.1 application
- Default: Puma (in test/development)
- Production: Any Rack-compatible server (Puma, Unicorn, Passenger)
- Binds to 0.0.0.0:3000 by default

**Request Flow:**
1. Authentication (session, API key, OAuth, HTTP Basic)
2. Authorization (role-based permissions)
3. Controller action
4. View rendering (ERB templates)

### 3.2 Background Workers

**ActiveJob Backend:**
- Default: Inline (synchronous)
- Production: Configurable (Sidekiq, Resque, etc.)

**Job Types:**
- Email delivery (async)
- Project destruction (async)
- Webhook delivery (async)

### 3.3 Scheduled Tasks (Cron)

No built-in scheduler. Recommended cron jobs:

```bash
# Fetch repository changesets
*/5 * * * * cd /path/to/redmine && bundle exec rake redmine:fetch_changesets RAILS_ENV=production

# Send issue reminders
0 8 * * * cd /path/to/redmine && bundle exec rake redmine:send_reminders days=7 RAILS_ENV=production

# Receive emails (IMAP)
*/5 * * * * cd /path/to/redmine && bundle exec rake redmine:email:receive_imap RAILS_ENV=production
```

### 3.4 System API

`SysController` provides endpoints for external tools:
- `GET /sys/projects` - List projects
- `POST /sys/projects/:id/repository` - Create repository
- `GET/POST /sys/fetch_changesets` - Trigger changeset fetch

## 4. Plugin Architecture

### 4.1 Plugin System

Plugins can extend Redmine via:
- Custom models, controllers, views
- Menu items
- Permissions and project modules
- Activity providers
- Wiki formatters
- Hooks (view and controller)
- Custom field formats

### 4.2 Hook Points

The hook system allows plugins to inject content:
- View hooks (HTML injection)
- Controller hooks (action callbacks)
- Model hooks (lifecycle callbacks)

### 4.3 Plugin Directory Structure

```
plugins/
  plugin_name/
    init.rb           # Plugin registration
    app/              # MVC components
    config/
      routes.rb       # Plugin routes
      locales/        # Translations
    lib/              # Library code
    assets/           # Static assets
    Gemfile           # Plugin dependencies
```

## 5. Technology Stack Summary

| Component | Technology | Version |
|-----------|------------|---------|
| Language | Ruby | >= 3.2.0, < 3.5.0 |
| Framework | Rails | 8.1.2 |
| Asset Pipeline | Propshaft | ~> 1.3.0 |
| JavaScript | Stimulus.js + Importmap | ~> 1.3 |
| Text Formatting | CommonMark, Textile | commonmarker ~> 2.6.0 |
| PDF Generation | RBPDF | ~> 1.21.4 |
| OAuth2 | Doorkeeper | ~> 5.8.2 |
| 2FA | ROTP + RQRCode | >= 5.0.0 |
| Email CSS | Roadie | ~> 3.4.0 |
| Image Processing | MiniMagick | ~> 5.2.0 |
| Code Highlighting | Rouge | ~> 4.5 |
| HTML Sanitization | Sanitize | ~> 7.0 |
| HTTP Client | REST-Client | ~> 2.1 |

## 6. Uncertainties and Investigation Items

1. **Background Job Backend**: Production deployments may use various backends (Sidekiq, Resque). Need to confirm target architecture preference.

2. **File Storage**: Large deployments may use S3 or other object storage. Current codebase assumes local filesystem.

3. **Search Backend**: No dedicated search engine. Full-text search relies on database. May need Elasticsearch for scale.

4. **Caching Strategy**: No Redis/Memcached integration visible. May need for session storage and caching at scale.

5. **Plugin Ecosystem**: Unknown which plugins are in use. Migration scope may expand based on plugin dependencies.
