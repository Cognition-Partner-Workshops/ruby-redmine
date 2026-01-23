# Phase 2: Authentication Strategy

This document describes the authentication and authorization integration approach for the Spring Boot landing zone.

## Overview

The Spring Boot service must authenticate users using the same mechanisms as the existing Rails Redmine application to ensure seamless operation during the migration period. Both applications share the same database, allowing the Spring Boot service to validate credentials against the existing user data.

## Authentication Methods

The service supports multiple authentication methods in order of precedence:

### 1. API Key Authentication

**Header**: `X-Redmine-API-Key`
**Query Parameter**: `key`

API keys are stored in the `tokens` table with `action = 'api'`. The Spring Boot service validates API keys by looking up the associated user.

```java
@Query("""
    SELECT u FROM User u
    WHERE u.id = (
        SELECT t.userId FROM Token t
        WHERE t.value = :apiKey AND t.action = 'api'
    )
    """)
Optional<User> findByApiKey(@Param("apiKey") String apiKey);
```

**Flow:**
1. Extract API key from header or query parameter
2. Look up token in database
3. Retrieve associated user
4. Verify user is active (status = 1)
5. Create authentication context

### 2. HTTP Basic Authentication

**Header**: `Authorization: Basic <base64(username:password)>`

HTTP Basic authentication validates credentials against the `users` table using Redmine's password hashing algorithm.

**Password Hashing:**
Redmine uses SHA-1 with salt: `SHA1(salt + SHA1(password))`

```java
public boolean checkPassword(String clearPassword) {
    if (hashedPassword == null || salt == null) {
        return false;
    }
    String hashed = sha1(salt + sha1(clearPassword));
    return hashedPassword.equals(hashed);
}
```

**Flow:**
1. Decode Base64 credentials
2. Look up user by login
3. Verify password hash
4. Verify user is active
5. Create authentication context

### 3. Session Token Authentication (Future)

**Cookie**: `_redmine_session`

Session-based authentication will be implemented for web UI integration. This requires parsing Rails session cookies and validating against the `tokens` table.

### 4. OAuth2 Bearer Token (Future)

**Header**: `Authorization: Bearer <token>`

OAuth2 authentication will validate tokens against the `oauth_access_tokens` table (Doorkeeper).

## Authorization Model

### Permission System

Redmine uses a role-based access control (RBAC) model:

```
User → Member → Role → Permissions
         ↓
      Project
```

**Key Tables:**
- `users`: User accounts
- `members`: User-project membership
- `member_roles`: Role assignments
- `roles`: Permission collections

### Permission Checking

The `AuthorizationService` implements permission checking compatible with Redmine:

```java
public boolean hasPermission(User user, Project project, String permission) {
    // Admin users have all permissions
    if (user.isAdmin()) {
        return true;
    }
    
    // Check project membership
    Optional<Member> member = memberRepository.findByUserIdAndProjectId(
        user.getId(), project.getId());
    
    if (member.isPresent()) {
        return member.get().getRoles().stream()
            .anyMatch(role -> role.hasPermission(permission));
    }
    
    // Check non-member role for public projects
    return hasNonMemberPermission(project, permission);
}
```

### Built-in Roles

| Role | Builtin ID | Description |
|------|------------|-------------|
| Non-member | 1 | Permissions for logged-in users without membership |
| Anonymous | 2 | Permissions for unauthenticated users |

### Time Tracking Permissions

| Permission | Description |
|------------|-------------|
| `view_time_entries` | View time entries |
| `log_time` | Create time entries |
| `edit_time_entries` | Edit any time entry |
| `edit_own_time_entries` | Edit own time entries |
| `log_time_for_other_users` | Log time for other users |

### Visibility Rules

Time entry visibility is controlled by role settings:

| Visibility | Description |
|------------|-------------|
| `all` | Can see all time entries in project |
| `own` | Can only see own time entries |

```java
public boolean canViewTimeEntry(User user, TimeEntry entry) {
    // Users can always see their own entries
    if (user.getId().equals(entry.getUserId())) {
        return true;
    }
    
    // Check role visibility setting
    Member member = memberRepository.findByUserIdAndProjectId(
        user.getId(), entry.getProject().getId());
    
    for (Role role : member.getRoles()) {
        if ("all".equals(role.getTimeEntriesVisibility())) {
            return true;
        }
    }
    
    return user.isAdmin();
}
```

## Security Configuration

### Spring Security Setup

```java
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
            .sessionManagement(session -> 
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**", "/demo/**").permitAll()
                .anyRequest().authenticated())
            .addFilterBefore(apiKeyAuthFilter, UsernamePasswordAuthenticationFilter.class)
            .httpBasic(basic -> basic.realmName("Redmine API"));
        
        return http.build();
    }
}
```

### Filter Chain Order

1. `CorrelationIdFilter` - Add correlation ID to MDC
2. `ApiKeyAuthenticationFilter` - Check for API key
3. `BasicAuthenticationFilter` - Check for HTTP Basic
4. `AuthorizationFilter` - Enforce access rules

## Stub Implementation

For development and testing, a stub authentication provider can be used:

```java
@Profile("stub")
@Component
public class StubAuthenticationProvider implements AuthenticationProvider {
    
    @Override
    public Authentication authenticate(Authentication auth) {
        User stubUser = new User();
        stubUser.setId(1L);
        stubUser.setLogin(auth.getName());
        stubUser.setAdmin(true);
        stubUser.setStatus(User.STATUS_ACTIVE);
        
        return new RedmineAuthentication(stubUser);
    }
}
```

Enable with: `SPRING_PROFILES_ACTIVE=stub`

## Security Headers

The service includes security headers in all responses:

| Header | Value |
|--------|-------|
| `X-Content-Type-Options` | `nosniff` |
| `X-Frame-Options` | `DENY` |
| `X-XSS-Protection` | `1; mode=block` |
| `X-Correlation-Id` | Request correlation ID |

## Error Responses

Authentication and authorization errors return appropriate HTTP status codes:

| Status | Condition |
|--------|-----------|
| 401 Unauthorized | Missing or invalid credentials |
| 403 Forbidden | Valid credentials but insufficient permissions |

Error responses do not include detailed error messages to prevent information leakage.

## Testing Authentication

### Unit Tests

```java
@Test
void apiKeyAuthentication_validKey_authenticatesUser() {
    // Given
    String apiKey = "valid-api-key";
    User user = createTestUser();
    when(userRepository.findByApiKey(apiKey)).thenReturn(Optional.of(user));
    
    // When
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader("X-Redmine-API-Key", apiKey);
    filter.doFilterInternal(request, response, chain);
    
    // Then
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    assertThat(auth).isNotNull();
    assertThat(auth.getPrincipal()).isEqualTo(user);
}
```

### Integration Tests

```java
@Test
void listTimeEntries_withValidApiKey_returnsOk() {
    mockMvc.perform(get("/time_entries.json")
            .header("X-Redmine-API-Key", "valid-key"))
        .andExpect(status().isOk());
}

@Test
void listTimeEntries_withInvalidApiKey_returnsUnauthorized() {
    mockMvc.perform(get("/time_entries.json")
            .header("X-Redmine-API-Key", "invalid-key"))
        .andExpect(status().isUnauthorized());
}
```

## Migration Considerations

### Shared Session State

During migration, users may have active sessions in both Rails and Spring Boot. The shared database ensures:

1. API keys work in both applications
2. Password changes take effect immediately
3. User status changes (lock/unlock) apply to both

### Two-Factor Authentication

Redmine supports 2FA via TOTP. The Spring Boot service should:

1. Check if 2FA is enabled for the user
2. Require 2FA verification for sensitive operations
3. Share 2FA state with Rails application

This is planned for a future phase.

## Security Checklist

- [x] API key authentication implemented
- [x] HTTP Basic authentication implemented
- [x] Password hashing compatible with Redmine
- [x] Role-based authorization implemented
- [x] Visibility rules enforced
- [x] Security headers configured
- [ ] Session token authentication (future)
- [ ] OAuth2 authentication (future)
- [ ] Two-factor authentication (future)
- [ ] Rate limiting (future)
