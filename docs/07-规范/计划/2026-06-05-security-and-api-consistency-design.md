---
kind: 工作
status: 进行中
updated: 2026-06-05
---

# Design Spec: ProManage Backend Security and API Consistency Fixes (Stage 1)

*   **Date**: 2026-06-05
*   **Version**: 1.0.0
*   **Status**: Approved
*   **Scope**: ProManage Backend (promanage-backend)

---

## 1. Context and Goals

During the comprehensive review of the ProManage backend repository, several security vulnerabilities (BOLA/IDOR) and API design inconsistencies were identified. This document specifies the design for the Stage 1 remediation plan.

The goals of this fix are:
1.  **Remediate FolderShare BOLA Vulnerability (CRITICAL)**: Ensure users cannot create shares or revoke shares for folders they do not own or manage within their project scope.
2.  **Remediate Subscription BOLA Vulnerability (HIGH)**: Ensure users can only update subscription records owned by themselves.
3.  **Align ChangeRequest Status Values (HIGH)**: Align the returned status string values of the `/implement` and `/complete` endpoints with the database schema's `ChangeRequestStatus` enum values (`IMPLEMENTED` and `CLOSED`).
4.  **Enforce Validation in PolicyController (HIGH)**: Enforce Bean Validation (`@Valid`) on create, update, and status endpoints.
5.  **Secure User Password Serialization (HIGH)**: Mask the user password hash dynamically during JSON serialization using Jackson annotations.

---

## 2. Detailed Technical Design

### 2.1 FolderShare Authorization Fix

The `FolderShareController` endpoints will be secured by integrating authorization checks at the controller level using Spring Security's `@PreAuthorize` annotation referencing `DocumentPermissionService`.

1.  **Expose `canManageFolderShare` in `DocumentPermissionService`**:
    *   Inject `DocumentFolderMapper` into `DocumentPermissionService` using constructor injection.
    *   Verify: User is a Super Admin (`hasSystemAdminPermission`) **OR** User is the creator of the folder (`creatorId`) **OR** User is a Project Admin (`hasProjectAdminPermission`) in the folder's parent project.
    
    ```java
    public boolean canManageFolderShare(Long userId, Long folderId) {
        if (userId == null || folderId == null) {
            return false;
        }
        if (hasSystemAdminPermission(userId)) {
            return true;
        }
        DocumentFolder folder = documentFolderMapper.selectById(folderId);
        if (folder == null || folder.getDeleted()) {
            return false;
        }
        return userId.equals(folder.getCreatorId()) || hasProjectAdminPermission(folder.getProjectId(), userId);
    }
    ```

2.  **Controller Annotation in `FolderShareController`**:
    *   Add `@PreAuthorize("@documentPermissionService.canManageFolderShare(authentication.principal.id, #folderId) or hasRole('ADMIN')")` to the following methods:
        *   `createShare`
        *   `createExternalShare`
        *   `getShares`
        *   `revokeShare`

### 2.2 Subscription Authorization Fix

1.  **Update `ISubscriptionService` & `SubscriptionServiceImpl`**:
    *   Change method signature of `updateSubscription` to accept `userId`:
        ```java
        Subscription updateSubscription(Long id, Subscription subscription, Long userId);
        ```
    *   Add check inside `SubscriptionServiceImpl.updateSubscription`:
        ```java
        if (existing.getUserId() != null && !userId.equals(existing.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权修改该订阅");
        }
        ```

2.  **Update `SubscriptionController`**:
    *   Pass `userId` in `update` method:
        ```java
        @PutMapping("/subscriptions/{id}")
        @PreAuthorize("isAuthenticated()")
        public Result<Subscription> update(@PathVariable Long id, @RequestBody UpdateSubscriptionRequest request) {
            Subscription subscription = new Subscription();
            subscription.setPlan(request.getPlan());
            subscription.setStatus(request.getStatus());
            subscription.setAutoRenew(request.getAutoRenew());
            subscription.setStartAt(request.getStartAt());
            subscription.setEndAt(request.getEndAt());
            Long userId = SecurityUtils.getCurrentUserId().orElse(null);
            return Result.success(subscriptionService.updateSubscription(id, subscription, userId));
        }
        ```

### 2.3 ChangeRequest Status Alignment

Update endpoints in `ChangeRequestController` to output values mapped to the database enum to prevent mismatches in frontend logic:

*   **Endpoint**: `POST /api/v1/change-requests/{changeRequestId}/implement`
    *   Returns `"status": ChangeRequestStatus.IMPLEMENTED.getCode()` (corresponds to `"IMPLEMENTED"`) instead of `"IMPLEMENTING"`.
*   **Endpoint**: `POST /api/v1/change-requests/{changeRequestId}/complete`
    *   Returns `"status": ChangeRequestStatus.CLOSED.getCode()` (corresponds to `"CLOSED"`) instead of `"DONE"`.

### 2.4 PolicyController Input Validation

Enable Spring Boot's request body validation:
*   Add `@jakarta.validation.Valid` to the `@RequestBody PolicyCreateRequest request` parameter in `createPolicy`.
*   Add `@jakarta.validation.Valid` to the `@RequestBody PolicyUpdateRequest request` parameter in `updatePolicy`.
*   Add `@jakarta.validation.constraints.NotNull(message = "启用状态不能为空")` to the `enabled` field of `StatusUpdateRequest`.
*   Add `@jakarta.validation.Valid` to the `@RequestBody StatusUpdateRequest request` parameter in `updatePolicyStatus`.

### 2.5 User Password Masking

Prevent Jackson from serializing `User.password` when returning user objects in any API payload:
*   Annotate `User.password` field:
    ```java
    @com.fasterxml.jackson.annotation.JsonProperty(access = com.fasterxml.jackson.annotation.JsonProperty.Access.WRITE_ONLY)
    private String password;
    ```

---

## 3. Testing and Verification Plan

1.  **Unit & Integration Tests**:
    *   Verify FolderShare creation with an unauthorized user returns `403 FORBIDDEN`.
    *   Verify Subscription updates by a different user returns `403 FORBIDDEN`.
    *   Verify status mapping in ChangeRequest returns `IMPLEMENTED` and `CLOSED`.
    *   Verify Policy controller validation rejects empty policy names with `400 BAD REQUEST`.
    *   Verify JSON serialization of User entity does not include the password key.
2.  **Compilation Check**:
    *   Compile the Maven project (`mvn clean compile`) to ensure zero build errors.
