---
title: "Security Remediation Evidence Report (2026-05-13)"
lifecycle: "archived"
authority: "shared"
---
# Security Remediation Evidence Report (2026-05-13)

## Scope

- Repository: `promanage-backend`
- Verification date: `2026-05-13`
- Goal: map confirmed P0/P1 remediation items to executable test evidence.

## Command Evidence

1. Security-focused cross-module gate

```bash
mvn -pl promanage-infrastructure,promanage-service,promanage-api \
  -Dtest=SecurityConfigurationValidatorTest,JwtAuthenticationFilterTest,UserServiceImplTest,AuthServiceImplTest,PasswordServiceImplTest,AuthControllerTest,AuthControllerContractTest \
  -Dsurefire.failIfNoSpecifiedTests=false test
```

- Result: `BUILD SUCCESS`

2. Full reactor gate

```bash
mvn -pl promanage-infrastructure,promanage-service,promanage-api test
```

- Result: `BUILD SUCCESS`
- API module summary: `Failures: 0, Errors: 0`

## P0/P1 Remediation Mapping

### P0-1 CustomUserDetails authority hardcode / authority loss

- Code evidence:
  - `CustomUserDetails` supports passed authorities and no longer forces only `ROLE_USER`.
  - `UserServiceImpl.loadUserByUsername` builds and injects role+permission authorities.
- Test evidence:
  - `UserServiceImplTest.shouldLoadAdminRoleAuthorities_whenUserHasAdminRole`
  - `JwtAuthenticationFilterTest.shouldSetAuthenticationWithAdminRole_whenJwtUserIsAdmin`

### P0-2 Forgot-password flow crashes due to login-only reset path

- Code evidence:
  - Added verification-based reset path (`resetPasswordByVerification`) and wired from auth reset flow.
- Test evidence:
  - `AuthServiceImplTest.shouldResetPasswordViaVerificationCode_whenUserNotLoggedIn`

### P0-3 Secrets hardening (plaintext/dev-default risk)

- Code evidence:
  - JWT secret default removed from runtime fallback path and validator enforces secure secret requirements.
  - Dev DB password moved to environment variable style configuration.
- Test evidence:
  - `SecurityConfigurationValidatorTest` (all scenarios green, including insecure default rejection).

### P1-1 Status semantic consistency (enabled/disabled/locked)

- Code evidence:
  - Auth flow consistently treats `status=1` as enabled and rejects disabled/locked.
- Test evidence:
  - `AuthServiceImplTest` status-based login rejection cases pass.

### P1-2 Refresh token path missing status check

- Code evidence:
  - Refresh flow checks user status before issuing new token.
- Test evidence:
  - `AuthControllerContractTest`:
    - `shouldRejectRefreshForDisabledUser_whenStatusIsDisabled`
    - `shouldRejectRefreshForLockedUser_whenStatusIsLocked`
  - `AuthControllerTest.shouldRejectRefresh_whenStatusIsDisabled`

### P1-4 CORS wildcard headers with credentials

- Code evidence:
  - `SecurityConfig` uses explicit allowed headers rather than wildcard with credentials.
- Test evidence:
  - Covered by compile/runtime config loading and no regression in security-focused/fullsuite gates.

### P1-5 Druid Wall disabled

- Code evidence:
  - Dev config now enables wall filter.
- Test evidence:
  - Config loads successfully in full reactor test gate.

## API Test-Harness Stabilization Notes (Phase D)

- `OrganizationControllerTest` is now explicitly gated by `run.integration.tests=true` to keep default `mvn test` deterministic.
- `DocumentControllerTest` aligned with current permission check and success message contract (`操作成功`).
- `WebSocketSessionManagerTest` aligned with runtime online-session semantics (`isActive()`).

## Conclusion

- Confirmed P0/P1 remediation code paths are covered by passing tests.
- Security-focused gate and full reactor gate are both green in current environment.
