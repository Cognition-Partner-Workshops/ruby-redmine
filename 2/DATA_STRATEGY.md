# Phase 2: Data Strategy

This document defines the database access approach, ownership boundaries, and migration rules for the Spring Boot landing zone.

## Overview

During the migration period, both the Rails Redmine application and the Spring Boot service share the same database. This shared database approach minimizes data synchronization complexity while enabling gradual migration of functionality.

## Database Architecture

### Shared Database Model

```
┌─────────────────────────────────────────────────────────────┐
│                    Shared Database                           │
│                  (PostgreSQL / MySQL)                        │
├─────────────────────────────────────────────────────────────┤
│                                                              │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐         │
│  │   users     │  │  projects   │  │   issues    │         │
│  └─────────────┘  └─────────────┘  └─────────────┘         │
│                                                              │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐         │
│  │time_entries │  │   members   │  │    roles    │         │
│  └─────────────┘  └─────────────┘  └─────────────┘         │
│                                                              │
│  ┌─────────────┐  ┌─────────────┐  ┌─────────────┐         │
│  │   tokens    │  │enumerations │  │  settings   │         │
│  └─────────────┘  └─────────────┘  └─────────────┘         │
│                                                              │
└─────────────────────────────────────────────────────────────┘
              │                             │
              ▼                             ▼
    ┌─────────────────┐           ┌─────────────────┐
    │  Rails Redmine  │           │  Spring Boot    │
    │  (Full Access)  │           │ (Limited Access)│
    └─────────────────┘           └─────────────────┘
```

### Connection Configuration

```yaml
spring:
  datasource:
    url: ${DATABASE_URL:jdbc:postgresql://localhost:5432/redmine}
    username: ${DATABASE_USERNAME:redmine}
    password: ${DATABASE_PASSWORD:redmine}
    hikari:
      maximum-pool-size: ${DATABASE_POOL_SIZE:10}
      minimum-idle: 2
      idle-timeout: 30000
      connection-timeout: 20000
      max-lifetime: 1800000
```

### Connection Pool Sizing

| Environment | Rails Pool | Spring Pool | Total |
|-------------|------------|-------------|-------|
| Development | 5 | 5 | 10 |
| Staging | 10 | 10 | 20 |
| Production | 25 | 10 | 35 |

**Note**: Total connections should not exceed database max_connections minus overhead.

## Table Ownership

### Ownership Model

Tables are classified by ownership during migration:

| Ownership | Rails | Spring Boot |
|-----------|-------|-------------|
| Rails-owned | Read/Write | Read-only |
| Spring-owned | Read-only | Read/Write |
| Shared | Read/Write | Read/Write |

### Current Ownership Assignment

#### Rails-Owned Tables (Read-Only for Spring Boot)

| Table | Description |
|-------|-------------|
| `users` | User accounts |
| `projects` | Project definitions |
| `issues` | Issue tracking |
| `members` | Project membership |
| `member_roles` | Role assignments |
| `roles` | Permission definitions |
| `tokens` | Authentication tokens |
| `enumerations` | Lookup values |
| `settings` | Application settings |
| `custom_fields` | Custom field definitions |
| `custom_values` | Custom field values |
| `workflows` | Workflow definitions |
| `trackers` | Issue types |
| `issue_statuses` | Issue statuses |
| `versions` | Project versions |
| `wiki_*` | Wiki tables |
| `documents` | Documents |
| `news` | News items |
| `boards` | Forum boards |
| `messages` | Forum messages |
| `attachments` | File attachments |
| `journals` | Change history |
| `changesets` | SCM commits |
| `repositories` | SCM repositories |

#### Spring-Owned Tables (Phase 2: Time Tracking)

| Table | Description |
|-------|-------------|
| `time_entries` | Time log entries |

**Note**: During migration, Rails retains write access to `time_entries` until traffic is fully migrated.

### Read/Write Restrictions

Spring Boot entities are configured to enforce ownership:

```java
// Read-only entity example
@Entity
@Table(name = "users")
@Immutable  // Hibernate annotation for read-only
public class User {
    // ...
}

// Read-write entity example
@Entity
@Table(name = "time_entries")
public class TimeEntry {
    // Full CRUD operations allowed
}
```

## Schema Compatibility

### Rules for Schema Changes

1. **No Breaking Changes**: Schema changes must not break Rails
2. **Additive Only**: Only add columns, don't remove or rename
3. **Default Values**: New columns must have defaults
4. **Nullable**: New columns should be nullable initially
5. **No Constraints**: Don't add constraints that Rails doesn't expect

### Migration Strategy

Flyway is configured but disabled by default:

```yaml
spring:
  flyway:
    enabled: false
    baseline-on-migrate: true
    locations: classpath:db/migration
```

**Rationale**: Schema changes should be coordinated with Rails migrations to maintain compatibility.

### Adding New Columns

If Spring Boot needs a new column:

1. Create Rails migration first
2. Deploy Rails with migration
3. Update Spring Boot entity
4. Deploy Spring Boot

Example migration coordination:

```ruby
# Rails migration (deploy first)
class AddCustomFieldToTimeEntries < ActiveRecord::Migration[7.0]
  def change
    add_column :time_entries, :custom_data, :jsonb, default: {}
  end
end
```

```java
// Spring Boot entity (deploy after Rails)
@Entity
@Table(name = "time_entries")
public class TimeEntry {
    @Column(name = "custom_data", columnDefinition = "jsonb")
    private String customData;
}
```

## Transaction Management

### Isolation Level

Both applications use the database default isolation level (typically READ COMMITTED).

### Transaction Boundaries

```java
@Service
public class TimeEntryService {
    
    @Transactional
    public TimeEntry create(TimeEntryRequest request, User user) {
        // Single transaction for create operation
    }
    
    @Transactional(readOnly = true)
    public Page<TimeEntry> findWithFilters(...) {
        // Read-only transaction for queries
    }
}
```

### Optimistic Locking

If tables have `lock_version` column, use optimistic locking:

```java
@Entity
public class TimeEntry {
    @Version
    @Column(name = "lock_version")
    private Integer lockVersion;
}
```

### Long-Running Transactions

Avoid long-running transactions:
- Keep transactions short (< 1 second)
- Don't hold transactions during external calls
- Use pagination for large result sets

## Data Consistency

### Eventual Consistency

During migration, some data may be temporarily inconsistent:

1. **Cache Invalidation**: Rails caches may not reflect Spring Boot changes immediately
2. **Denormalized Fields**: Spring Boot updates denormalized fields (tyear, tmonth, tweek)
3. **Timestamps**: Both apps update `updated_on` timestamps

### Consistency Guarantees

| Operation | Guarantee |
|-----------|-----------|
| Single record CRUD | Strong consistency |
| Cross-table operations | Transaction-scoped |
| Aggregate queries | Read-committed |

## Monitoring

### Database Metrics

Monitor via Actuator/Prometheus:

| Metric | Description |
|--------|-------------|
| `hikaricp_connections_active` | Active connections |
| `hikaricp_connections_idle` | Idle connections |
| `hikaricp_connections_pending` | Pending connections |
| `hikaricp_connections_timeout_total` | Connection timeouts |

### Query Performance

Enable slow query logging:

```yaml
logging:
  level:
    org.hibernate.SQL: DEBUG
    org.hibernate.type.descriptor.sql.BasicBinder: TRACE
```

### Health Check

Database health is included in actuator health endpoint:

```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "validationQuery": "isValid()"
      }
    }
  }
}
```

## Future: Database Split

After migration is complete, consider splitting the database:

### Option 1: Separate Schema

```
┌─────────────────────────────────────────────────────────────┐
│                    PostgreSQL Instance                       │
├─────────────────────────────────────────────────────────────┤
│  ┌─────────────────────┐  ┌─────────────────────┐          │
│  │   redmine schema    │  │  timetracking schema│          │
│  │   (Rails tables)    │  │  (Spring tables)    │          │
│  └─────────────────────┘  └─────────────────────┘          │
└─────────────────────────────────────────────────────────────┘
```

### Option 2: Separate Database

```
┌─────────────────────┐    ┌─────────────────────┐
│  Redmine Database   │    │ TimeTracking Database│
│  (Rails)            │    │ (Spring Boot)        │
└─────────────────────┘    └─────────────────────┘
         │                          │
         └──────────┬───────────────┘
                    │
            ┌───────────────┐
            │  CDC / Sync   │
            │  (Debezium)   │
            └───────────────┘
```

### Option 3: Event Sourcing

```
┌─────────────────────┐    ┌─────────────────────┐
│  Rails Redmine      │    │  Spring Boot        │
└─────────────────────┘    └─────────────────────┘
         │                          │
         └──────────┬───────────────┘
                    │
            ┌───────────────┐
            │  Event Store  │
            │  (Kafka)      │
            └───────────────┘
```

## Backup and Recovery

### Backup Strategy

- Full database backups continue as before
- No separate backup needed for Spring Boot data
- Point-in-time recovery covers both applications

### Disaster Recovery

1. Restore database from backup
2. Both Rails and Spring Boot connect to restored database
3. No additional synchronization needed

## Security

### Database Credentials

- Use separate database users if possible
- Spring Boot user should have limited permissions
- Never commit credentials to source control

### Connection Security

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/redmine?ssl=true&sslmode=require
```

### Audit Trail

Time entry changes are tracked via:
- `created_on` timestamp
- `updated_on` timestamp
- `author_id` (who created the entry)
- `user_id` (who the time is logged for)

## Checklist

- [x] Shared database connection configured
- [x] Connection pooling configured
- [x] Read-only entities for Rails-owned tables
- [x] Transaction management configured
- [x] Health check for database connectivity
- [ ] Slow query monitoring (production)
- [ ] Database user permissions (production)
- [ ] SSL/TLS connection (production)
- [ ] Backup verification (production)
