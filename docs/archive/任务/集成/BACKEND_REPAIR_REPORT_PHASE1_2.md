---
title: "ProManage Backend Repair Report"
category: "报告"
scope: "shared"
type: "report"
lifecycle: "archived"
authority: "shared"
---
# ProManage Backend Repair Report

**Date:** 2026-05-09
**Status:** Phase 1 & 2 Complete
**Total Issues Fixed:** 2 P0 Critical Issues

---

## Phase 1: Fix Logical Delete Configuration (COMPLETED)

### Problem
The database schema used `deleted` BOOLEAN field for logical deletion, but MyBatis Plus was configured with `deletedAt` TIMESTAMP field. This mismatch caused logical deletion to **completely fail** - deleted records were still visible in queries.

### Root Cause
- **Database:** All tables use `deleted BOOLEAN NOT NULL DEFAULT FALSE`
- **Java Entity:** BaseEntity used `deletedAt LocalDateTime` with @TableLogic
- **MyBatis Plus Config:** `logic-delete-field: deletedAt`, `logic-delete-value: now()`, `logic-not-delete-value: null`

### Changes Made

#### 1. BaseEntity.java
**File:** `backend/promanage-common/src/main/java/com/promanage/common/entity/BaseEntity.java`

**Before:**
```java
@TableLogic
@TableField(value = "deleted_at")
@JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
@Schema(description = "删除时间", example = "2025-09-30 11:00:00")
private LocalDateTime deletedAt;
```

**After:**
```java
@TableLogic
@TableField(value = "deleted")
@Schema(description = "逻辑删除标志", example = "false")
private Boolean deleted;
```

**Methods Updated:**
```java
public Boolean getDeleted() {
    return deleted != null && deleted;
}

public void setDeleted(Boolean deleted) {
    this.deleted = deleted;
}
```

#### 2. application.yml
**File:** `backend/promanage-api/src/main/resources/application.yml`

**Before:**
```yaml
logic-delete-field: deletedAt
logic-delete-value: now()
logic-not-delete-value: null
```

**After:**
```yaml
logic-delete-field: deleted
true
logic-not-delete-value: false
```

#### 3. SQL Queries Updated (OrganizationMapper.java)
**File:** `backend/promanage-service/src/main/java/com/promanage/service/mapper/OrganizationMapper.java`

- All 11 queries updated from `deleted_at IS NULL` to `deleted = FALSE`
- Methods affected: `findBySlug`, `existsBySlug`, `findByCreatedBy`, `findByActiveStatus`, `findBySubscriptionPlan`, `countAll`, `countByActiveStatus`, `findByNameLike`, `countBySubscriptionPlan`, `findExpiringSubscriptions`, `findExpiredSubscriptions`, `findOrganizationsWithoutSubscription`

#### 4. SQL Query Updated (TaskAttachmentMapper.java)
**File:** `backend/promanage-service/src/main/java/com/promanage/service/mapper/TaskAttachmentMapper.java`

- Updated from `deleted_at IS NULL` to `deleted = FALSE`

#### 5. DTO Mappers Updated
Updated `@Mapping(target = "deletedAt", ignore = true)` to `@Mapping(target = "deleted", ignore = true)` in:
- `backend/promanage-dto/src/main/java/com/promanage/dto/mapper/OrganizationMapper.java`
- `backend/promanage-api/src/main/java/com/promanage/api/mapper/TagDtoMapper.java`
- `backend/promanage-service/src/main/java/com/promanage/service/mapper/ProjectDtoMapper.java`
- `backend/promanage-service/src/main/java/com/promanage/service/converter/ProjectConverter.java`
- `backend/promanage-service/src/main/java/com/promanage/service/converter/UserConverter.java`
- `backend/promanage-service/src/main/java/com/promanage/service/converter/DocumentConverter.java`

### Verification
- [x] Field type matches database schema (BOOLEAN)
- [x] MyBatis Plus configuration aligned with field
- [x] All SQL queries use correct field name and boolean comparison
- [x] All DTO mappers reference correct field name

---

## Phase 2: Add @PreAuthorize to Missing Controllers (COMPLETED)

### Problem
Three controllers had **no @PreAuthorize annotations**, allowing any authenticated user to access all endpoints regardless of their permissions:
- ChangeRequestController
- NotificationController  
- TestCaseController

### Changes Made

#### 1. ChangeRequestController.java
**File:** `backend/promanage-api/src/main/java/com/promanage/api/controller/ChangeRequestController.java`

Added import:
```java
import org.springframework.security.access.prepost.PreAuthorize;
```

Added permissions to 8 endpoints:
| Endpoint | Method | Permission |
|----------|--------|------------|
| GET /projects/{projectId}/change-requests | getChangeRequests | change:list |
| POST /projects/{projectId}/change-requests | createChangeRequest | change:create |
| GET /change-requests/{changeRequestId} | getChangeRequest | change:view |
| PUT /change-requests/{changeRequestId} | updateChangeRequest | change:update |
| POST /change-requests/{changeRequestId}/submit | submitChangeRequest | change:update |
| POST /change-requests/{changeRequestId}/approve | approveChangeRequest | change:approve |
| GET /change-requests/{changeRequestId}/impact-analysis | getChangeRequestImpactAnalysis | change:view |
| POST /change-requests/{changeRequestId}/impact-analysis | analyzeChangeRequestImpact | change:update |
| GET /change-requests/{changeRequestId}/approvals | getChangeRequestApprovalHistory | change:view |

#### 2. NotificationController.java
**File:** `backend/promanage-api/src/main/java/com/promanage/api/controller/NotificationController.java`

Added import:
```java
import org.springframework.security.access.prepost.PreAuthorize;
```

Added permissions to 9 endpoints:
| Endpoint | Method | Permission |
|----------|--------|------------|
| POST /send | sendNotification | notification:send |
| GET /list | getUserNotifications | notification:view |
| GET /unread-count | getUnreadCount | notification:view |
| GET /type/{type} | getNotificationsByType | notification:view |
| POST /{id}/read | markAsRead | notification:update |
| POST /batch | batchOperation | notification:update |
| POST /read-all | markAllAsRead | notification:update |
| DELETE /{id} | deleteNotification | notification:delete |
| GET /related | getNotificationsByRelatedData | notification:view |

#### 3. TestCaseController.java
**File:** `backend/promanage-api/src/main/java/com/promanage/api/controller/TestCaseController.java`

Added import:
```java
import org.springframework.security.access.prepost.PreAuthorize;
```

Added permissions to 10 endpoints:
| Endpoint | Method | Permission |
|----------|--------|------------|
| GET /projects/{projectId}/test-cases | getTestCases | testcase:list |
| POST /projects/{projectId}/test-cases | createTestCase | testcase:create |
| GET /test-cases/{testCaseId} | getTestCase | testcase:view |
| PUT /test-cases/{testCaseId} | updateTestCase | testcase:update |
| DELETE /test-cases/{testCaseId} | deleteTestCase | testcase:delete |
| POST /test-cases/{testCaseId}/execute | executeTestCase | testcase:execute |
| POST /test-cases/{testCaseId}/assign | assignTestCase | testcase:update |
| POST /test-cases/{testCaseId}/copy | copyTestCase | testcase:create |
| GET /test-cases/{testCaseId}/executions | getTestCaseExecutions | testcase:view |
| GET /projects/{projectId}/test-cases/statistics | getProjectTestCaseStatistics | testcase:view |

### Verification
- [x] All three controllers now have @PreAuthorize on every endpoint
- [x] Permission naming follows existing convention (resource:action)
- [x] Read operations use :view/:list, write operations use :create/:update/:delete
- [x] Special actions have specific permissions (change:approve, testcase:execute, notification:send)

---

## Summary

### Issues Fixed
1. **P0 - Logical Delete Failure:** Fixed field mismatch between Java entity (deletedAt TIMESTAMP) and database schema (deleted BOOLEAN)
2. **P0 - Missing Authorization:** Added @PreAuthorize to 27 endpoints across 3 controllers

### Files Modified
- `backend/promanage-common/src/main/java/com/promanage/common/entity/BaseEntity.java`
- `backend/promanage-api/src/main/resources/application.yml`
- `backend/promanage-service/src/main/java/com/promanage/service/mapper/OrganizationMapper.java`
- `backend/promanage-service/src/main/java/com/promanage/service/mapper/TaskAttachmentMapper.java`
- `backend/promanage-dto/src/main/java/com/promanage/dto/mapper/OrganizationMapper.java`
- `backend/promanage-api/src/main/java/com/promanage/api/mapper/TagDtoMapper.java`
- `backend/promanage-service/src/main/java/com/promanage/service/mapper/ProjectDtoMapper.java`
- `backend/promanage-service/src/main/java/com/promanage/service/converter/ProjectConverter.java`
- `backend/promanage-service/src/main/java/com/promanage/service/converter/UserConverter.java`
- `backend/promanage-service/src/main/java/com/promanage/service/converter/DocumentConverter.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/ChangeRequestController.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/NotificationController.java`
- `backend/promanage-api/src/main/java/com/promanage/api/controller/TestCaseController.java`

### Next Steps
- Phase 3: Add core module unit tests (target 50%+ coverage)
- Phase 4: Verify multi-tenant isolation

---

**Report Generated:** 2026-05-09
**Repair Status:** 2/4 Phases Complete
