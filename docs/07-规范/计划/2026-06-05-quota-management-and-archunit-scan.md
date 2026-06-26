---
kind: 工作
status: 进行中
updated: 2026-06-05
---

# Stage 3 Spec: Commercial Quota Management & ArchUnit Controller Security Scanning

This specification outlines the requirements and design for:
1. **Commercial Quota Aspect**: Enforcing plan-based limits on project, document, and task creation across organizations.
2. **ArchUnit Security Scan**: Automating checks to ensure all controller methods are secured with `@PreAuthorize`.

---

## 1. Commercial Quotas & License Limits

### Plan Quota Definitions
Every organization is associated with a `License` which contains a `planType` and `status`. We define the resource quotas as follows:

| Plan Type | Max Projects | Max Documents | Max Tasks |
| :--- | :--- | :--- | :--- |
| **FREE** | 5 | 50 | 100 |
| **TRIAL** | 10 | 100 | 200 |
| **ENTERPRISE** / **ACTIVE** / **PROFESSIONAL** / **PRO** / others | Unlimited (`Integer.MAX_VALUE`) | Unlimited (`Integer.MAX_VALUE`) | Unlimited (`Integer.MAX_VALUE`) |

### Aspect Interception Design (`LicenseQuotaAspect`)
Instead of modifying core service code, we use a Spring AOP aspect to intercept resource creation.

#### Pointcuts
1. **Project Creation**:
   `execution(* com.promanage.service.impl.ProjectServiceImpl.createProject(..))`
2. **Document Creation**:
   `execution(* com.promanage.service.impl.DocumentServiceImpl.createDocument(..))`
3. **Task Creation**:
   `execution(* com.promanage.service.impl.TaskServiceImpl.createTask(..))`

#### Validation Flow
1. **Resolve Organization ID**:
   * For **Project**: Look up the operator's organization from their user record, or fallback to the requested organization ID.
   * For **Document**: Look up the project's organization ID.
   * For **Task**: Look up the project's organization ID.
2. **Retrieve License**:
   * Call `licenseService.ensureTrialLicense(organizationId, null)` which retrieves the latest license or initializes a default trial one if none exists.
3. **Check License Validity**:
   * Verify if status is `"ACTIVE"` or `"TRIAL"`. If not (e.g., `"EXPIRED"`), throw `BusinessException(ResultCode.FORBIDDEN, "组织许可证状态不可用: " + status)`.
4. **Enforce Quotas**:
   * Get quota limits based on the plan type.
   * Count the number of active (non-deleted) resources under the organization.
   * If `currentCount >= maxQuota`, throw `BusinessException(ResultCode.OPERATION_FAILED, "配额超限...")`.

---

## 2. ArchUnit Controller Security Scanning

We introduce an automated scan to prevent new controllers/endpoints from bypassing security filters by forgetting `@PreAuthorize`.

### Scan Criteria
1. Scan all public methods in classes within `com.promanage.api.controller..*` that end with `Controller`.
2. Exempt `AuthController` and `TestController` as they are designated public authentication/diagnostic endpoints.
3. Check if the method is annotated with mapping annotations (`@RequestMapping`, `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping`, `@PatchMapping`).
4. If it is an endpoint, assert that the method itself or its declaring class is annotated with `@PreAuthorize`.
