# Phase 1: Time Tracking API Catalog

## Overview

This document catalogs all HTTP endpoints for the Time Tracking bounded context, including authentication requirements, authorization rules, request/response formats, and side effects.

## Authentication Methods

The Time Tracking API supports multiple authentication methods:

| Method | Description | Header/Parameter |
|--------|-------------|------------------|
| Session | Cookie-based web session | `_redmine_session` cookie |
| API Key (Header) | API key in request header | `X-Redmine-API-Key: <key>` |
| API Key (Query) | API key as query parameter | `?key=<api_key>` |
| HTTP Basic | Username/password | `Authorization: Basic <base64>` |
| Atom Feed | API key for feed access | `?key=<api_key>` |

## Authorization Permissions

| Permission | Description |
|------------|-------------|
| `:view_time_entries` | View time entries in project |
| `:log_time` | Create new time entries |
| `:edit_time_entries` | Edit any time entries in project |
| `:edit_own_time_entries` | Edit only own time entries |
| `:log_time_for_other_users` | Log time on behalf of other users |

### Visibility Rules

Time entry visibility is controlled by `Role.time_entries_visibility`:

- `'all'`: User can see all time entries in projects they have access to
- `'own'`: User can only see their own time entries

## Endpoints

### 1. List Time Entries

**Endpoint:** `GET /time_entries`

**Project-scoped:** `GET /projects/:project_id/time_entries`

**Authentication:** Required (Session, API Key, HTTP Basic, Atom)

**Authorization:** `:view_time_entries` permission on project(s)

**Formats:** HTML, JSON, XML, CSV, Atom

**Query Parameters:**

| Parameter | Type | Description |
|-----------|------|-------------|
| `project_id` | integer | Filter by project ID |
| `user_id` | integer | Filter by user ID |
| `activity_id` | integer | Filter by activity ID |
| `issue_id` | integer | Filter by issue ID |
| `spent_on` | date | Filter by spent date (supports operators) |
| `from` | date | Start date filter |
| `to` | date | End date filter |
| `hours` | float | Filter by hours (supports operators) |
| `comments` | string | Filter by comments (contains) |
| `limit` | integer | Pagination limit (API) |
| `offset` | integer | Pagination offset (API) |
| `sort` | string | Sort field |
| `order` | string | Sort direction (asc/desc) |

**Response (JSON/XML):**

```json
{
  "time_entries": [
    {
      "id": 1,
      "project": {"id": 1, "name": "Project Name"},
      "issue": {"id": 123},
      "user": {"id": 2, "name": "John Smith"},
      "activity": {"id": 9, "name": "Development"},
      "hours": 2.5,
      "comments": "Worked on feature",
      "spent_on": "2024-01-15",
      "created_on": "2024-01-15T10:30:00Z",
      "updated_on": "2024-01-15T10:30:00Z",
      "custom_fields": []
    }
  ],
  "total_count": 100,
  "offset": 0,
  "limit": 25
}
```

**Status Codes:**

| Code | Description |
|------|-------------|
| 200 | Success |
| 401 | Unauthorized (not authenticated) |
| 403 | Forbidden (no permission) |

**Side Effects:** None (read-only)

---

### 2. Show Time Entry

**Endpoint:** `GET /time_entries/:id`

**Authentication:** Required (API Key, HTTP Basic)

**Authorization:** `:view_time_entries` permission on project, subject to visibility rules

**Formats:** JSON, XML (HTML returns 406 Not Acceptable)

**Response (JSON/XML):**

```json
{
  "time_entry": {
    "id": 1,
    "project": {"id": 1, "name": "Project Name"},
    "issue": {"id": 123},
    "user": {"id": 2, "name": "John Smith"},
    "activity": {"id": 9, "name": "Development"},
    "hours": 2.5,
    "comments": "Worked on feature",
    "spent_on": "2024-01-15",
    "created_on": "2024-01-15T10:30:00Z",
    "updated_on": "2024-01-15T10:30:00Z",
    "custom_fields": []
  }
}
```

**Status Codes:**

| Code | Description |
|------|-------------|
| 200 | Success |
| 401 | Unauthorized |
| 403 | Forbidden |
| 404 | Not found |
| 406 | Not acceptable (HTML format) |

**Side Effects:** None (read-only)

---

### 3. Create Time Entry

**Endpoint:** `POST /time_entries`

**Project-scoped:** `POST /projects/:project_id/time_entries`

**Issue-scoped:** `POST /issues/:issue_id/time_entries`

**Authentication:** Required (Session, API Key, HTTP Basic)

**Authorization:** `:log_time` permission on project; `:log_time_for_other_users` to set different user_id

**Formats:** HTML, JSON, XML

**Request Body:**

```json
{
  "time_entry": {
    "project_id": 1,
    "issue_id": 123,
    "spent_on": "2024-01-15",
    "hours": 2.5,
    "activity_id": 9,
    "comments": "Worked on feature",
    "user_id": 2,
    "custom_field_values": {
      "10": "value"
    }
  }
}
```

**Required Fields:**

- `project_id` (or `issue_id` to infer project)
- `hours`
- `activity_id`
- `spent_on`

**Conditionally Required (based on settings):**

- `issue_id` (if `timelog_required_fields` includes 'issue_id')
- `comments` (if `timelog_required_fields` includes 'comments')

**Response (Success - JSON/XML):**

```json
{
  "time_entry": {
    "id": 456,
    "project": {"id": 1, "name": "Project Name"},
    "issue": {"id": 123},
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

**Response (Error - JSON/XML):**

```json
{
  "errors": ["Hours cannot be blank", "Activity is invalid"]
}
```

**Status Codes:**

| Code | Description |
|------|-------------|
| 201 | Created |
| 401 | Unauthorized |
| 403 | Forbidden |
| 422 | Unprocessable Entity (validation errors) |

**Side Effects:**

| Effect | Description |
|--------|-------------|
| DB Write | Creates `time_entries` record |
| Webhook | Triggers `time_entry.created` webhook event |

---

### 4. Update Time Entry

**Endpoint:** `PUT /time_entries/:id`

**Authentication:** Required (Session, API Key, HTTP Basic)

**Authorization:** `:edit_time_entries` OR (`:edit_own_time_entries` AND user owns entry)

**Formats:** HTML, JSON, XML

**Request Body:**

```json
{
  "time_entry": {
    "hours": 3.0,
    "comments": "Updated comment",
    "activity_id": 10,
    "spent_on": "2024-01-16",
    "issue_id": 124,
    "project_id": 2,
    "user_id": 3
  }
}
```

**Response (Success):** 204 No Content (empty body)

**Response (Error - JSON/XML):**

```json
{
  "errors": ["Hours cannot be blank"]
}
```

**Status Codes:**

| Code | Description |
|------|-------------|
| 204 | No Content (success) |
| 401 | Unauthorized |
| 403 | Forbidden |
| 404 | Not found |
| 422 | Unprocessable Entity (validation errors) |

**Side Effects:**

| Effect | Description |
|--------|-------------|
| DB Write | Updates `time_entries` record |
| Webhook | Triggers `time_entry.updated` webhook event |

---

### 5. Delete Time Entry

**Endpoint:** `DELETE /time_entries/:id`

**Authentication:** Required (Session, API Key, HTTP Basic)

**Authorization:** `:edit_time_entries` OR (`:edit_own_time_entries` AND user owns entry)

**Formats:** HTML, JSON, XML

**Response (Success):** 204 No Content (empty body)

**Response (Error - JSON/XML):**

```json
{
  "errors": ["Unable to delete time entry"]
}
```

**Status Codes:**

| Code | Description |
|------|-------------|
| 204 | No Content (success) |
| 401 | Unauthorized |
| 403 | Forbidden |
| 404 | Not found |
| 422 | Unprocessable Entity (deletion failed) |

**Side Effects:**

| Effect | Description |
|--------|-------------|
| DB Write | Deletes `time_entries` record |
| Webhook | Triggers `time_entry.deleted` webhook event |

---

### 6. Bulk Delete Time Entries

**Endpoint:** `DELETE /time_entries/destroy`

**Authentication:** Required (Session)

**Authorization:** `:edit_time_entries` OR (`:edit_own_time_entries` AND user owns all entries)

**Formats:** HTML

**Request Parameters:**

| Parameter | Type | Description |
|-----------|------|-------------|
| `ids` | array | Array of time entry IDs to delete |

**Status Codes:**

| Code | Description |
|------|-------------|
| 302 | Redirect (success or failure with flash message) |
| 403 | Forbidden |
| 404 | Not found |

**Side Effects:**

| Effect | Description |
|--------|-------------|
| DB Write | Deletes multiple `time_entries` records (transactional) |
| Webhook | Triggers `time_entry.deleted` for each entry |

---

### 7. Time Report

**Endpoint:** `GET /time_entries/report`

**Project-scoped:** `GET /projects/:project_id/time_entries/report`

**Authentication:** Required (Session)

**Authorization:** `:view_time_entries` permission

**Formats:** HTML, CSV

**Query Parameters:**

| Parameter | Type | Description |
|-----------|------|-------------|
| `criteria[]` | array | Grouping criteria (project, user, issue, activity, tracker, version, category, status) |
| `columns` | string | Time period columns (year, month, week, day) |
| `from` | date | Start date |
| `to` | date | End date |
| (all filter parameters from list endpoint) | | |

**Available Criteria:**

- `project` - Group by project
- `user` - Group by user
- `issue` - Group by issue
- `activity` - Group by activity
- `tracker` - Group by issue tracker
- `version` - Group by issue version
- `category` - Group by issue category
- `status` - Group by issue status
- `cf_<id>` - Group by custom field

**Status Codes:**

| Code | Description |
|------|-------------|
| 200 | Success |
| 401 | Unauthorized |
| 403 | Forbidden |

**Side Effects:** None (read-only)

---

### 8. Bulk Edit Time Entries (Form)

**Endpoint:** `GET /time_entries/bulk_edit`

**Authentication:** Required (Session)

**Authorization:** `:edit_time_entries` OR `:edit_own_time_entries` on all selected entries

**Formats:** HTML

**Request Parameters:**

| Parameter | Type | Description |
|-----------|------|-------------|
| `ids` | array | Array of time entry IDs to edit |

**Status Codes:**

| Code | Description |
|------|-------------|
| 200 | Success |
| 403 | Forbidden |
| 404 | Not found |

**Side Effects:** None (read-only)

---

### 9. Bulk Update Time Entries

**Endpoint:** `POST /time_entries/bulk_update`

**Authentication:** Required (Session)

**Authorization:** `:edit_time_entries` OR `:edit_own_time_entries` on all selected entries

**Formats:** HTML

**Request Parameters:**

| Parameter | Type | Description |
|-----------|------|-------------|
| `ids` | array | Array of time entry IDs to update |
| `time_entry[project_id]` | integer | New project ID |
| `time_entry[issue_id]` | integer/string | New issue ID or 'none' to clear |
| `time_entry[activity_id]` | integer | New activity ID |
| `time_entry[hours]` | float | New hours |
| `time_entry[comments]` | string | New comments |
| `time_entry[spent_on]` | date | New spent date |
| `time_entry[custom_field_values]` | hash | Custom field values |

**Status Codes:**

| Code | Description |
|------|-------------|
| 302 | Redirect (success) |
| 200 | Render form with errors |
| 403 | Forbidden |
| 404 | Not found |

**Side Effects:**

| Effect | Description |
|--------|-------------|
| DB Write | Updates multiple `time_entries` records |
| Webhook | Triggers `time_entry.updated` for each entry |

---

## Error Response Format

All API errors follow this format:

**XML:**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<errors type="array">
  <error>Hours cannot be blank</error>
  <error>Activity is invalid</error>
</errors>
```

**JSON:**
```json
{
  "errors": ["Hours cannot be blank", "Activity is invalid"]
}
```

## Database Tables

### Primary Table: time_entries

| Column | Type | Nullable | Description |
|--------|------|----------|-------------|
| id | bigint | NO | Primary key |
| project_id | integer | NO | FK to projects |
| issue_id | integer | YES | FK to issues |
| user_id | integer | NO | FK to users (time logged for) |
| author_id | integer | YES | FK to users (who created entry) |
| activity_id | integer | NO | FK to enumerations |
| hours | float | NO | Hours logged |
| comments | varchar(1024) | YES | Comments |
| spent_on | date | NO | Date time was spent |
| tyear | integer | NO | Denormalized year |
| tmonth | integer | NO | Denormalized month |
| tweek | integer | NO | Denormalized week |
| created_on | datetime | NO | Creation timestamp |
| updated_on | datetime | NO | Last update timestamp |

### Reference Table: enumerations (TimeEntryActivity)

| Column | Type | Description |
|--------|------|-------------|
| id | bigint | Primary key |
| name | varchar(30) | Activity name |
| position | integer | Sort order |
| is_default | boolean | Default activity flag |
| active | boolean | Active flag |
| project_id | integer | Project-specific override |
| parent_id | integer | Parent activity (for overrides) |
| type | varchar | 'TimeEntryActivity' |

## Webhook Events

| Event | Trigger | Payload |
|-------|---------|---------|
| `time_entry.created` | After create commit | TimeEntry JSON |
| `time_entry.updated` | After update commit | TimeEntry JSON |
| `time_entry.deleted` | After destroy commit | TimeEntry JSON |
