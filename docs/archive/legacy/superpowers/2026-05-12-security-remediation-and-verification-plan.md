---
title: "Security Remediation Implementation Plan"
lifecycle: "archived"
authority: "shared"
---
# Security Remediation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix all confirmed P0/P1 security defects from the review, then close P2 correctness/quality issues with auditable test evidence.

**Architecture:** Keep existing module boundaries (`promanage-infrastructure` for auth filter/security config, `promanage-service` for user/auth business logic, `promanage-api` for endpoint contract checks). Use test-first workflow for each defect: contract/unit test fails first, then minimal implementation to pass.

**Tech Stack:** Spring Boot 3.5.6, Java 21, Spring Security, JUnit5, Mockito, MockMvc, Flyway, PostgreSQL.

---

## File Structure Map

- `promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/CustomUserDetails.java`
- `promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/JwtAuthenticationFilter.java`
- `promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/SecurityConfig.java`
- `promanage-infrastructure/src/main/java/com/promanage/infrastructure/config/SecurityConfigurationValidator.java`
- `promanage-service/src/main/java/com/promanage/service/impl/UserServiceImpl.java`
- `promanage-service/src/main/java/com/promanage/service/impl/AuthServiceImpl.java`
- `promanage-common/src/main/java/com/promanage/common/entity/User.java`
- `promanage-api/src/main/java/com/promanage/api/controller/AuthController.java`
- `promanage-api/src/main/resources/application-dev.yml`
- `promanage-api/src/main/resources/application.yml`
- `promanage-infrastructure/src/test/java/com/promanage/infrastructure/security/JwtAuthenticationFilterTest.java`
- `promanage-infrastructure/src/test/java/com/promanage/infrastructure/config/SecurityConfigurationValidatorTest.java`
- `promanage-service/src/test/java/com/promanage/service/impl/UserServiceImplTest.java`
- `promanage-service/src/test/java/com/promanage/service/impl/AuthServiceImplTest.java`
- `promanage-api/src/test/java/com/promanage/api/controller/AuthControllerTest.java`

### Task 1: P0-1 Fix JWT authority loss (ROLE_USER hardcode)

**Files:**
- Modify: `promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/CustomUserDetails.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/UserServiceImpl.java`
- Modify: `promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/JwtAuthenticationFilter.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/UserServiceImplTest.java`
- Test: `promanage-infrastructure/src/test/java/com/promanage/infrastructure/security/JwtAuthenticationFilterTest.java`

- [ ] **Step 1: Write failing tests for effective authorities**
```java
@Test
void shouldLoadAdminRoleAuthorities_whenUserHasAdminRole() { ... }

@Test
void shouldSetAuthenticationWithAdminRole_whenJwtUserIsAdmin() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-service,promanage-infrastructure -Dtest=UserServiceImplTest,JwtAuthenticationFilterTest test`  
Expected: FAIL showing authorities are only `ROLE_USER`.

- [ ] **Step 3: Implement minimal fix**
```java
public static CustomUserDetails create(User user, Collection<? extends GrantedAuthority> authorities) { ... }
```
```java
List<GrantedAuthority> authorities = buildAuthoritiesFromRolesAndPermissions(user.getId());
return CustomUserDetails.create(user, authorities);
```
```java
// JwtAuthenticationFilter keeps using UserDetailsService; now loaded authorities are real
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-service,promanage-infrastructure -Dtest=UserServiceImplTest,JwtAuthenticationFilterTest test`  
Expected: PASS, admin user gets `ROLE_ADMIN` in SecurityContext.

- [ ] **Step 5: Commit**
```bash
git add promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/CustomUserDetails.java promanage-service/src/main/java/com/promanage/service/impl/UserServiceImpl.java promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/JwtAuthenticationFilter.java promanage-service/src/test/java/com/promanage/service/impl/UserServiceImplTest.java promanage-infrastructure/src/test/java/com/promanage/infrastructure/security/JwtAuthenticationFilterTest.java
git commit -m "fix(security): restore real roles/permissions for jwt-authenticated users"
```

### Task 2: P0-2 Fix forgot-password crash path

**Files:**
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/AuthServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/UserServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/service/IUserService.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/AuthServiceImplTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/UserServiceImplTest.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/AuthControllerTest.java`

- [ ] **Step 1: Write failing tests for forgot-password reset without login**
```java
@Test
void shouldResetPasswordViaVerificationCode_whenUserNotLoggedIn() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-service,promanage-api -Dtest=AuthServiceImplTest,AuthControllerTest test`  
Expected: FAIL with UNAUTHORIZED from `SecurityUtils.getCurrentUserId()`.

- [ ] **Step 3: Implement dedicated verification reset method**
```java
void resetPasswordByVerification(Long id, String newPassword);
```
```java
// no current-user requirement; still validate password policy and update hash
```
```java
// AuthServiceImpl.resetPassword() calls resetPasswordByVerification()
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-service,promanage-api -Dtest=AuthServiceImplTest,AuthControllerTest test`  
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add promanage-service/src/main/java/com/promanage/service/impl/AuthServiceImpl.java promanage-service/src/main/java/com/promanage/service/impl/UserServiceImpl.java promanage-service/src/main/java/com/promanage/service/service/IUserService.java promanage-service/src/test/java/com/promanage/service/impl/AuthServiceImplTest.java promanage-service/src/test/java/com/promanage/service/impl/UserServiceImplTest.java promanage-api/src/test/java/com/promanage/api/controller/AuthControllerTest.java
git commit -m "fix(auth): separate verification-based password reset from admin reset flow"
```

### Task 3: P0-3 Secrets incident response and config hardening

**Files:**
- Modify: `promanage-api/src/main/resources/application-dev.yml`
- Modify: `promanage-api/src/main/resources/application.yml`
- Modify: `promanage-infrastructure/src/main/java/com/promanage/infrastructure/config/SecurityConfigurationValidator.java`
- Test: `promanage-infrastructure/src/test/java/com/promanage/infrastructure/config/SecurityConfigurationValidatorTest.java`

- [ ] **Step 1: Write failing config validation test**
```java
@Test
void shouldFailStartup_whenJwtSecretUsesDefaultPlaceholderValue() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-infrastructure -Dtest=SecurityConfigurationValidatorTest test`  
Expected: FAIL because validator reads wrong property key and does not block current default patterns.

- [ ] **Step 3: Implement hardening**
```yaml
password: ${DB_PASSWORD}
jwt:
  secret: ${JWT_SECRET}
```
```java
@Value("${jwt.secret:}") // align with actual property
```
```java
if (secretContainsKnownTemplateOrDefault) throw new IllegalStateException(...);
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-infrastructure -Dtest=SecurityConfigurationValidatorTest test`  
Expected: PASS.

- [ ] **Step 5: Execute incident steps (manual gate)**
Runbook:
1. Rotate DB password and JWT secret immediately.
2. Invalidate refresh tokens / force re-login.
3. Audit recent DB connections and credential usage.
4. Open separate ticket for git history secret purge.

- [ ] **Step 6: Commit**
```bash
git add promanage-api/src/main/resources/application-dev.yml promanage-api/src/main/resources/application.yml promanage-infrastructure/src/main/java/com/promanage/infrastructure/config/SecurityConfigurationValidator.java promanage-infrastructure/src/test/java/com/promanage/infrastructure/config/SecurityConfigurationValidatorTest.java
git commit -m "fix(security): remove plaintext defaults and enforce strict secret validation"
```

### Task 4: P1-1 and P1-2 User status semantics and refresh checks

**Files:**
- Modify: `promanage-common/src/main/java/com/promanage/common/entity/User.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/AuthServiceImpl.java`
- Modify: `promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/CustomUserDetails.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/controller/AuthController.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/AuthServiceImplTest.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/AuthControllerTest.java`

- [ ] **Step 1: Write failing tests for status checks**
```java
@Test
void shouldRejectLogin_whenStatusIsDisabledOrLocked() { ... }

@Test
void shouldRejectRefresh_whenStatusIsDisabledOrLocked() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-service,promanage-api -Dtest=AuthServiceImplTest,AuthControllerTest test`  
Expected: FAIL (current logic allows wrong state combinations).

- [ ] **Step 3: Implement canonical status rules**
```java
// Canonical: 1=enabled, 0=disabled, 2=locked
if (status == null || status != 1) reject;
isAccountNonLocked -> status != 2;
isEnabled -> status == 1;
```
```java
// refresh path also checks status
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-service,promanage-api -Dtest=AuthServiceImplTest,AuthControllerTest test`  
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add promanage-common/src/main/java/com/promanage/common/entity/User.java promanage-service/src/main/java/com/promanage/service/impl/AuthServiceImpl.java promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/CustomUserDetails.java promanage-api/src/main/java/com/promanage/api/controller/AuthController.java promanage-service/src/test/java/com/promanage/service/impl/AuthServiceImplTest.java promanage-api/src/test/java/com/promanage/api/controller/AuthControllerTest.java
git commit -m "fix(auth): align user status semantics across login refresh and security checks"
```

### Task 5: P1-4/P1-5 + P2 cleanups

**Files:**
- Modify: `promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/SecurityConfig.java`
- Modify: `promanage-api/src/main/resources/application-dev.yml`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/PasswordServiceImpl.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/controller/AuthController.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/AuthControllerTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/PasswordServiceImplTest.java`

- [ ] **Step 1: Write failing tests/lints for remaining issues**
```java
@Test
void shouldUseGetForMeEndpointContract() { ... }
@Test
void shouldRejectCommonWeakPasswords() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-service,promanage-api -Dtest=PasswordServiceImplTest,AuthControllerTest test`  
Expected: FAIL before implementation.

- [ ] **Step 3: Implement fixes**
```java
configuration.setAllowedHeaders(List.of("Authorization","Content-Type","X-Requested-With"));
```
```yaml
spring:
  datasource:
    druid:
      wall:
        enabled: true
```
```java
@GetMapping("/me")
```
```java
// expand weak password list and special-char policy
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-service,promanage-api -Dtest=PasswordServiceImplTest,AuthControllerTest test`  
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add promanage-infrastructure/src/main/java/com/promanage/infrastructure/security/SecurityConfig.java promanage-api/src/main/resources/application-dev.yml promanage-service/src/main/java/com/promanage/service/impl/PasswordServiceImpl.java promanage-api/src/main/java/com/promanage/api/controller/AuthController.java promanage-service/src/test/java/com/promanage/service/impl/PasswordServiceImplTest.java promanage-api/src/test/java/com/promanage/api/controller/AuthControllerTest.java
git commit -m "chore(security): tighten cors wall config and close remaining auth quality gaps"
```

## Global Verification Gate

- [ ] `mvn -pl promanage-infrastructure,promanage-service,promanage-api -DskipTests compile` passes
- [ ] `mvn -pl promanage-infrastructure,promanage-service,promanage-api test` passes
- [ ] JWT flow smoke:
  - login admin -> access `/api/v1/admin/**` is 200
  - login normal user -> access `/api/v1/admin/**` is 403
- [ ] forgot-password E2E:
  - send code -> reset -> login with new password succeeds
- [ ] refresh status gate:
  - set user status=0/2 -> refresh returns 401/403
- [ ] secret gate:
  - missing/weak/default JWT secret blocks startup

## Rollback Strategy

- Each task is isolated and committed independently.
- If any task regresses auth flow, revert that single commit and keep previous green tasks.
- Do not combine P0 fixes with P2 style cleanups in the same commit.

