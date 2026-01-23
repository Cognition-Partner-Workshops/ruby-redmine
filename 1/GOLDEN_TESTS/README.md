# Golden Master Tests for Time Tracking API

This directory contains golden master tests that capture the current Rails behavior for the Time Tracking bounded context. These tests serve as executable specifications for the Spring Boot migration.

## Directory Structure

```
GOLDEN_TESTS/
├── README.md                    # This file
├── fixtures/                    # Test data fixtures
│   └── time_entries.yml         # Time entry test data
├── snapshots/                   # Expected response snapshots
│   ├── list_time_entries.json
│   ├── show_time_entry.json
│   ├── create_time_entry.json
│   └── error_responses.json
├── normalization_rules.rb       # Rules for normalizing nondeterministic fields
└── time_entries_api_test.rb     # Golden master test suite
```

## Running Tests

```bash
# Run all golden master tests
bundle exec rake test TEST=1/GOLDEN_TESTS/time_entries_api_test.rb RAILS_ENV=test

# Run with verbose output
bundle exec rake test TEST=1/GOLDEN_TESTS/time_entries_api_test.rb RAILS_ENV=test TESTOPTS="--verbose"
```

## Normalization Rules

The following fields are normalized to ensure deterministic test results:

| Field | Normalization | Reason |
|-------|---------------|--------|
| `id` | Replaced with `<ID>` | Auto-generated |
| `created_on` | Replaced with `<TIMESTAMP>` | Server-generated |
| `updated_on` | Replaced with `<TIMESTAMP>` | Server-generated |
| `Location` header | ID portion replaced | Contains auto-generated ID |

## Test Categories

### 1. List Endpoint Tests
- Basic listing with pagination
- Filtering by project, user, activity, issue
- Date range filtering
- Sorting and ordering
- Response envelope structure

### 2. Show Endpoint Tests
- Successful retrieval
- Not found handling
- Permission denied handling
- Closed project access

### 3. Create Endpoint Tests
- Successful creation with issue_id
- Successful creation with project_id
- Custom field handling
- Validation error responses
- Permission denied responses
- Creating for other users

### 4. Update Endpoint Tests
- Successful update
- Validation error responses
- Permission denied responses
- Changing project/issue

### 5. Delete Endpoint Tests
- Successful deletion
- Permission denied responses
- Deletion failure handling

## Snapshot Format

Snapshots are stored as JSON with the following structure:

```json
{
  "test_name": "description of the test case",
  "request": {
    "method": "GET|POST|PUT|DELETE",
    "path": "/time_entries.json",
    "headers": {},
    "body": {}
  },
  "response": {
    "status": 200,
    "headers": {},
    "body": {}
  }
}
```

## Adding New Tests

1. Add test case to `time_entries_api_test.rb`
2. Run test to generate actual response
3. Review response and add to appropriate snapshot file
4. Apply normalization rules to snapshot
5. Verify test passes deterministically

## CI Integration

These tests are designed to run in CI with the following requirements:
- Database seeded with fixtures
- No external dependencies
- Deterministic ordering (use explicit sort)
- Normalized timestamps and IDs
