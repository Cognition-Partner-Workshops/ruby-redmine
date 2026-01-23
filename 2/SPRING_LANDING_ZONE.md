# Phase 2: Spring Boot Landing Zone

This document describes the architecture, conventions, and deployment procedures for the Spring Boot landing zone used in the Rails → Spring Boot migration.

## Overview

The Spring Boot landing zone provides a standardized foundation for incrementally migrating Redmine functionality from Rails to Spring Boot using the Strangler Fig pattern. It establishes shared conventions, cross-cutting concerns, and infrastructure that all migrated domain modules will use.

## Technology Stack

| Component | Technology | Version |
|-----------|------------|---------|
| Language | Java | 21 LTS |
| Framework | Spring Boot | 3.3.6 |
| Build Tool | Maven | 3.9+ |
| Database | PostgreSQL / MySQL | 16+ / 8+ |
| ORM | Spring Data JPA / Hibernate | 6.5+ |
| Security | Spring Security | 6.3+ |
| Observability | Micrometer + OpenTelemetry | 1.3+ |
| API Docs | SpringDoc OpenAPI | 2.6+ |
| Testing | JUnit 5 + Testcontainers | 5.10+ |

## Project Structure

```
2/CODEBASE/
├── pom.xml                              # Maven build configuration
├── Dockerfile                           # Container image definition
├── docker-compose.yml                   # Local development environment
├── run.sh                               # Convenience scripts
├── src/
│   ├── main/
│   │   ├── java/com/redmine/
│   │   │   ├── RedmineApplication.java  # Application entry point
│   │   │   ├── config/                  # Configuration classes
│   │   │   │   ├── SecurityConfig.java  # Security configuration
│   │   │   │   ├── WebConfig.java       # Web/CORS configuration
│   │   │   │   └── JpaConfig.java       # JPA/Transaction configuration
│   │   │   ├── controller/              # REST controllers
│   │   │   │   ├── DemoController.java  # Demo/health endpoints
│   │   │   │   └── TimeEntryController.java
│   │   │   ├── service/                 # Business logic
│   │   │   │   └── TimeEntryService.java
│   │   │   ├── repository/              # Data access
│   │   │   │   ├── UserRepository.java
│   │   │   │   ├── ProjectRepository.java
│   │   │   │   ├── TimeEntryRepository.java
│   │   │   │   ├── MemberRepository.java
│   │   │   │   └── RoleRepository.java
│   │   │   ├── model/
│   │   │   │   ├── entity/              # JPA entities
│   │   │   │   │   ├── User.java
│   │   │   │   │   ├── Project.java
│   │   │   │   │   ├── TimeEntry.java
│   │   │   │   │   ├── Role.java
│   │   │   │   │   ├── Member.java
│   │   │   │   │   └── Token.java
│   │   │   │   └── dto/                 # Data transfer objects
│   │   │   │       ├── ErrorResponse.java
│   │   │   │       ├── PaginatedResponse.java
│   │   │   │       ├── TimeEntryDto.java
│   │   │   │       ├── TimeEntryRequest.java
│   │   │   │       ├── TimeEntryResponse.java
│   │   │   │       └── TimeEntryListResponse.java
│   │   │   ├── security/                # Authentication/Authorization
│   │   │   │   ├── ApiKeyAuthenticationFilter.java
│   │   │   │   ├── RedmineAuthentication.java
│   │   │   │   ├── RedmineAuthenticationProvider.java
│   │   │   │   └── AuthorizationService.java
│   │   │   ├── exception/               # Exception handling
│   │   │   │   ├── GlobalExceptionHandler.java
│   │   │   │   ├── ValidationException.java
│   │   │   │   ├── ResourceNotFoundException.java
│   │   │   │   ├── ForbiddenException.java
│   │   │   │   └── UnauthorizedException.java
│   │   │   └── util/                    # Utilities
│   │   │       └── CorrelationIdFilter.java
│   │   └── resources/
│   │       ├── application.yml          # Application configuration
│   │       └── logback-spring.xml       # Logging configuration
│   └── test/
│       ├── java/com/redmine/
│       │   ├── RedmineApplicationTests.java
│       │   └── controller/
│       │       └── DemoControllerTest.java
│       └── resources/
│           └── application-test.yml
└── .github/workflows/
    └── ci.yml                           # CI/CD pipeline
```

## Running the Application

### Prerequisites

- Java 21 LTS
- Maven 3.9+
- Docker (optional, for containerized deployment)
- PostgreSQL or MySQL (or use Docker Compose)

### Local Development

```bash
cd 2/CODEBASE

# Build the application
./run.sh build

# Run tests
./run.sh test

# Start the application
./run.sh run

# Check code style
./run.sh lint

# Format code
./run.sh format
```

### Docker Deployment

```bash
cd 2/CODEBASE

# Build Docker image
./run.sh docker-build

# Start with Docker Compose (includes PostgreSQL)
./run.sh docker-run

# Stop Docker Compose
./run.sh docker-stop
```

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `local` |
| `DATABASE_URL` | JDBC connection URL | `jdbc:postgresql://localhost:5432/redmine` |
| `DATABASE_USERNAME` | Database username | `redmine` |
| `DATABASE_PASSWORD` | Database password | `redmine` |
| `DATABASE_POOL_SIZE` | Connection pool size | `10` |
| `SERVER_PORT` | HTTP server port | `8080` |
| `TRACING_SAMPLE_RATE` | Tracing sample rate | `1.0` |

## API Conventions

### Response Format

All API responses follow the Redmine API format for compatibility:

**Single Resource Response:**
```json
{
  "time_entry": {
    "id": 123,
    "project": {"id": 1, "name": "Project Name"},
    "issue": {"id": 456},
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

**List Response:**
```json
{
  "time_entries": [...],
  "total_count": 100,
  "offset": 0,
  "limit": 25
}
```

**Error Response:**
```json
{
  "errors": ["Hours cannot be blank", "Activity is invalid"]
}
```

### HTTP Status Codes

| Code | Meaning |
|------|---------|
| 200 | Success |
| 201 | Created |
| 204 | No Content (successful delete/update) |
| 400 | Bad Request |
| 401 | Unauthorized |
| 403 | Forbidden |
| 404 | Not Found |
| 422 | Unprocessable Entity (validation errors) |
| 500 | Internal Server Error |

### Pagination

All list endpoints support pagination via query parameters:
- `offset`: Starting position (default: 0)
- `limit`: Number of items to return (default: 25, max: 100)

## Demo Endpoints

The landing zone includes demo endpoints to verify the deployment:

| Endpoint | Description |
|----------|-------------|
| `GET /demo/health` | Health check with system info |
| `GET /demo/error-model` | Documentation of error response format |
| `GET /demo/routing` | Routing information for strangler fig pattern |

## Actuator Endpoints

Spring Actuator endpoints are available for monitoring:

| Endpoint | Description |
|----------|-------------|
| `GET /actuator/health` | Application health status |
| `GET /actuator/info` | Application information |
| `GET /actuator/metrics` | Application metrics |
| `GET /actuator/prometheus` | Prometheus metrics export |

## Integration with Rails

The Spring Boot service is designed to run alongside the existing Rails Redmine application using the Strangler Fig pattern:

1. **Shared Database**: Both applications connect to the same database
2. **API Gateway Routing**: Traffic is routed based on endpoint paths
3. **Feature Flags**: Routing can be toggled via configuration
4. **Gradual Migration**: Endpoints are migrated one at a time

See `DATA_STRATEGY.md` for database access policies and `AUTH_STRATEGY.md` for authentication integration details.

## Quality Gates

All code changes must pass:

1. **Build**: Maven compilation succeeds
2. **Tests**: All unit and integration tests pass
3. **Code Style**: Google Java Format compliance
4. **Coverage**: Test coverage report generated
5. **Security**: SpotBugs static analysis

## Next Steps

1. Review `AUTH_STRATEGY.md` for authentication implementation
2. Review `DATA_STRATEGY.md` for database access patterns
3. Review `OBSERVABILITY.md` for logging and metrics
4. Review `PHASE2_HANDOFF.md` for adding new modules
