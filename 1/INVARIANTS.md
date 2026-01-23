# Phase 1: Time Tracking Domain Invariants

This document captures the business rules, validations, state transitions, and permission rules for the Time Tracking bounded context. Each invariant is mapped to corresponding test cases in the golden master test suite.

## Overview

Domain invariants are rules that must always hold true for the system to be in a valid state. For the Time Tracking context, these include validation rules on the TimeEntry model, authorization rules for CRUD operations, and business logic constraints.

## 1. Validation Invariants

### 1.1 Required Fields

| Field | Condition | Error Message | Test Reference |
|-------|-----------|---------------|----------------|
| `project_id` | Always required | "Project cannot be blank" | `create_time_entry_missing_project_and_issue` |
| `user_id` | Always required | "User cannot be blank" | (auto-set to current user) |
| `author_id` | Always required | "Author cannot be blank" | (auto-set to current user) |
| `activity_id` | Always required | "Activity cannot be blank" | `create_time_entry_invalid_activity` |
| `hours` | Always required | "Hours cannot be blank" | `create_time_entry_missing_hours` |
| `spent_on` | Always required | "Spent on cannot be blank" | (validated by date validator) |
| `issue_id` | When `Setting.timelog_required_fields` includes 'issue_id' | "Issue cannot be blank" | N/A (setting-dependent) |
| `comments` | When `Setting.timelog_required_fields` includes 'comments' | "Comments cannot be blank" | N/A (setting-dependent) |

**Source:** `app/models/time_entry.rb:50-52`

```ruby
validates_presence_of :author_id, :user_id, :activity_id, :project_id, :hours, :spent_on
validates_presence_of :issue_id, :if => lambda {Setting.timelog_required_fields.include?('issue_id')}
validates_presence_of :comments, :if => lambda {Setting.timelog_required_fields.include?('comments')}
```

### 1.2 Numeric Constraints

| Constraint | Rule | Error Message | Test Reference |
|------------|------|---------------|----------------|
| Hours numeric | Must be a valid number | "Hours is not a number" | `create_time_entry_invalid_hours` |
| Hours positive | Must be >= 0 | "Hours is invalid" | `create_time_entry_negative_hours` |
| Hours non-zero | Must be > 0 unless `Setting.timelog_accept_0_hours?` | "Hours is invalid" | N/A (setting-dependent) |
| Hours max per day | Sum of hours for user+day <= `Setting.timelog_max_hours_per_day` | "Exceeds maximum hours per day" | N/A (setting-dependent) |

**Source:** `app/models/time_entry.rb:53, 163-177`

```ruby
validates_numericality_of :hours, :allow_nil => true, :message => :invalid

def validate_time_entry
  if hours
    errors.add :hours, :invalid if hours < 0
    errors.add :hours, :invalid if hours == 0.0 && hours_changed? && !Setting.timelog_accept_0_hours?

    max_hours = Setting.timelog_max_hours_per_day.to_f
    if hours_changed? && max_hours > 0.0
      logged_hours = other_hours_with_same_user_and_day
      if logged_hours + hours > max_hours
        errors.add(:base, I18n.t(:error_exceeds_maximum_hours_per_day, ...))
      end
    end
  end
end
```

### 1.3 String Length Constraints

| Field | Max Length | Error Message |
|-------|------------|---------------|
| `comments` | 1024 characters | "Comments is too long (maximum is 1024 characters)" |

**Source:** `app/models/time_entry.rb:54`

```ruby
validates_length_of :comments, :maximum => 1024, :allow_nil => true
```

### 1.4 Date Constraints

| Constraint | Rule | Error Message | Test Reference |
|------------|------|---------------|----------------|
| Valid date | `spent_on` must be a valid date | "Spent on is not a valid date" | N/A |
| No future dates | `spent_on` <= today unless `Setting.timelog_accept_future_dates?` | "Spent on cannot be a future date" | N/A (setting-dependent) |

**Source:** `app/models/time_entry.rb:55, 185`

```ruby
validates :spent_on, :date => true

errors.add :base, I18n.t(:error_spent_on_future_date) if !Setting.timelog_accept_future_dates? && (spent_on > user.today)
```

### 1.5 Referential Integrity

| Constraint | Rule | Error Message | Test Reference |
|------------|------|---------------|----------------|
| Valid project | `project_id` must reference existing project | "Project is invalid" | N/A |
| Valid issue | If `issue_id` set, must reference existing issue in same project | "Issue is invalid" | `create_time_entry_invalid_issue` |
| Valid activity | `activity_id` must reference active activity for project | "Activity is not included in the list" | `create_time_entry_invalid_activity` |
| Valid user | `user_id` must be assignable user (author or with permission) | "User is invalid" | `update_time_entry_invalid_user` |

**Source:** `app/models/time_entry.rb:179-184`

```ruby
errors.add :project_id, :invalid if project.nil?
if @invalid_user_id || (user_id_changed? && user_id != author_id && !self.assignable_users.map(&:id).include?(user_id))
  errors.add :user_id, :invalid
end
errors.add :issue_id, :invalid if (issue_id && !issue) || (issue && project!=issue.project) || @invalid_issue_id
errors.add :activity_id, :inclusion if activity_id_changed? && project && !project.activities.include?(activity)
```

### 1.6 Closed Issue Constraint

| Constraint | Rule | Error Message |
|------------|------|---------------|
| No time on closed issues | Cannot log time on closed issues unless `Setting.timelog_accept_closed_issues?` | "Cannot log time on a closed issue" |

**Source:** `app/models/time_entry.rb:186-188`

```ruby
if !Setting.timelog_accept_closed_issues? && issue&.closed? && issue.was_closed?
  errors.add :base, I18n.t(:error_spent_on_closed_issue)
end
```

## 2. Authorization Invariants

### 2.1 Permission Requirements

| Action | Required Permission | Additional Conditions | Test Reference |
|--------|--------------------|-----------------------|----------------|
| View time entries | `:view_time_entries` | Subject to visibility rules | `list_time_entries_unauthorized` |
| Create time entry | `:log_time` | On target project | `create_time_entry_forbidden` |
| Edit any time entry | `:edit_time_entries` | On entry's project | `update_time_entry_forbidden` |
| Edit own time entry | `:edit_own_time_entries` | User must own entry | `update_time_entry_forbidden` |
| Delete time entry | `:edit_time_entries` OR `:edit_own_time_entries` | Same as edit | `delete_time_entry_forbidden` |
| Log time for others | `:log_time_for_other_users` | Required to set different `user_id` | `create_time_entry_for_other_user` |

**Source:** `app/controllers/timelog_controller.rb:26-32`

```ruby
before_action :authorize, :only => [:show, :edit, :update, :bulk_edit, :bulk_update, :destroy]
accept_api_auth :index, :show, :create, :update, :destroy
```

### 2.2 Visibility Rules

Time entry visibility is controlled by `Role.time_entries_visibility`:

| Visibility Setting | Rule |
|--------------------|------|
| `'all'` | User can see all time entries in projects they have access to |
| `'own'` | User can only see their own time entries |

**Source:** `app/models/time_entry.rb:65-79`

```ruby
scope :visible, lambda {|*args|
  user = args.shift || User.current
  base = Project.allowed_to_condition(user, :view_time_entries, *args)
  scope = joins(:project).where(base)

  if user.admin?
    scope
  elsif user.memberships.any?
    scope.where(
      "#{table_name}.user_id = ? OR " +
      "(#{Member.table_name}.user_id = ? AND " +
      "(#{Role.table_name}.time_entries_visibility = 'all' OR " +
      "(#{Role.table_name}.time_entries_visibility = 'own' AND #{table_name}.user_id = ?)))",
      user.id, user.id, user.id
    ).joins(project: {memberships: :roles})
  else
    scope.where("#{table_name}.user_id = ?", user.id)
  end
}
```

### 2.3 Editability Rules

A time entry is editable by a user if:

1. The entry is visible to the user, AND
2. Either:
   - User owns the entry AND has `:edit_own_time_entries` permission, OR
   - User has `:edit_time_entries` permission

**Source:** `app/models/time_entry.rb:224-228`

```ruby
def editable_by?(usr)
  visible?(usr) && (
    (usr == user && usr.allowed_to?(:edit_own_time_entries, project)) || 
    usr.allowed_to?(:edit_time_entries, project)
  )
end
```

## 3. State Transition Invariants

### 3.1 Project Changes

| Transition | Rule |
|------------|------|
| Change project | Allowed if user has `:log_time` on new project |
| Change project with issue | Issue must be cleared or belong to new project |

### 3.2 Issue Changes

| Transition | Rule |
|------------|------|
| Set issue | Issue must belong to entry's project |
| Change issue | New issue must belong to entry's project |
| Clear issue | Always allowed |
| Change to issue in different project | Project is automatically updated |

**Source:** `app/controllers/timelog_controller.rb:622-637` (from tests)

### 3.3 User Changes

| Transition | Rule |
|------------|------|
| Change user_id | Requires `:log_time_for_other_users` permission |
| Set user_id on create | Requires `:log_time_for_other_users` permission |

## 4. Side Effect Invariants

### 4.1 Webhook Events

| Event | Trigger | Payload |
|-------|---------|---------|
| `time_entry.created` | After successful create commit | TimeEntry object |
| `time_entry.updated` | After successful update commit | TimeEntry object |
| `time_entry.deleted` | After successful destroy commit | TimeEntry object |

**Source:** `app/models/time_entry.rb:61-63`

```ruby
after_create_commit  ->{ Webhook.trigger('time_entry.created', self) }
after_update_commit  ->{ Webhook.trigger('time_entry.updated', self) }
after_destroy_commit ->{ Webhook.trigger('time_entry.deleted', self) }
```

### 4.2 Denormalized Fields

On save, the following fields are automatically computed:

| Field | Computation |
|-------|-------------|
| `tyear` | Year from `spent_on` |
| `tmonth` | Month from `spent_on` |
| `tweek` | Week number from `spent_on` |

**Source:** `app/models/time_entry.rb:195-199`

```ruby
def set_spent_on_attributes
  self.tyear = spent_on ? spent_on.year : nil
  self.tmonth = spent_on ? spent_on.month : nil
  self.tweek = spent_on ? Date.civil(spent_on.year, spent_on.month, spent_on.day).cweek : nil
end
```

### 4.3 Auto-Set Fields

| Field | Auto-Set Condition | Value |
|-------|-------------------|-------|
| `author_id` | On create if nil | `User.current.id` |
| `project_id` | On create if nil and issue_id set | `issue.project_id` |

**Source:** `app/models/time_entry.rb:56-57, 201-210`

```ruby
before_validation :set_project_if_nil
before_validation :set_author_if_nil

def set_project_if_nil
  self.project_id = issue.project_id if issue && project.nil?
end

def set_author_if_nil
  self.author = User.current if author.nil? && User.current
end
```

## 5. API Response Invariants

### 5.1 Response Envelope

| Endpoint | Success Envelope | Error Envelope |
|----------|------------------|----------------|
| GET /time_entries | `{"time_entries": [...], "total_count": N, "offset": N, "limit": N}` | N/A |
| GET /time_entries/:id | `{"time_entry": {...}}` | N/A |
| POST /time_entries | `{"time_entry": {...}}` | `{"errors": [...]}` |
| PUT /time_entries/:id | Empty body | `{"errors": [...]}` |
| DELETE /time_entries/:id | Empty body | `{"errors": [...]}` |

### 5.2 Hours Formatting

Hours in API responses are always rounded to 2 decimal places.

**Source:** `app/views/timelog/show.api.rsb:7`

```ruby
api.hours @time_entry.hours.round(2).to_f
```

### 5.3 Null Handling

| Field | Null Behavior |
|-------|---------------|
| `issue` | Omitted from response if nil |
| `comments` | Included as null/empty string |
| `custom_fields` | Empty array if none |

## 6. Test Mapping

| Invariant Category | Test File | Test Count |
|--------------------|-----------|------------|
| Required Fields | `time_entries_api_test.rb` | 3 |
| Numeric Constraints | `time_entries_api_test.rb` | 2 |
| Referential Integrity | `time_entries_api_test.rb` | 2 |
| Authorization | `time_entries_api_test.rb` | 4 |
| Side Effects | `time_entries_api_test.rb` | 3 |
| Response Structure | `time_entries_api_test.rb` | 2 |

## 7. Settings Dependencies

The following application settings affect Time Tracking behavior:

| Setting | Default | Effect |
|---------|---------|--------|
| `timelog_required_fields` | `[]` | Additional required fields |
| `timelog_accept_0_hours` | `false` | Allow zero hours |
| `timelog_accept_future_dates` | `true` | Allow future spent_on dates |
| `timelog_accept_closed_issues` | `false` | Allow time on closed issues |
| `timelog_max_hours_per_day` | `0` (unlimited) | Max hours per user per day |

These settings should be configurable in the Spring Boot implementation and tested with various combinations.
