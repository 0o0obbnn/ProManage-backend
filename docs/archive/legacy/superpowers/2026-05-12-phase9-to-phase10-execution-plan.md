---
title: "ProManage Phase9-Phase10 Implementation Plan"
lifecycle: "archived"
authority: "shared"
---
# ProManage Phase9-Phase10 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Complete production-grade delivery for Phase 9 (subscription + analytics), finish missing Phase 7/8 production pieces, and close Phase 10 cleanup with full regression evidence.

**Architecture:** Keep existing layered structure (`api/controller` + `service/service` + `service/impl` + `mapper` + `db/migration`). Replace temporary in-memory logic with DB-backed implementations and make file upload/download flow use MinIO-presigned URLs.

**Tech Stack:** Spring Boot 3.5.6, Java 21, MyBatis Plus, PostgreSQL/Flyway, JUnit5 + Mockito + MockMvc, Testcontainers (MinIO).

---

## File Structure Map

- `promanage-service/src/main/resources/db/migration/V1.0.7__create_subscription_and_attachment_tables.sql`
  - New schema for `tb_subscription`, `tb_document_attachment` and indexes.
- `promanage-service/src/main/java/com/promanage/service/entity/Subscription.java`
  - Add MyBatis Plus annotations and DB field mapping.
- `promanage-service/src/main/java/com/promanage/service/entity/DocumentAttachment.java`
  - New attachment entity.
- `promanage-service/src/main/java/com/promanage/service/mapper/SubscriptionMapper.java`
- `promanage-service/src/main/java/com/promanage/service/mapper/DocumentAttachmentMapper.java`
- `promanage-service/src/main/java/com/promanage/service/service/ISubscriptionService.java`
- `promanage-service/src/main/java/com/promanage/service/service/impl/SubscriptionServiceImpl.java`
- `promanage-service/src/main/java/com/promanage/service/service/IAnalyticsService.java`
- `promanage-service/src/main/java/com/promanage/service/service/impl/AnalyticsServiceImpl.java`
- `promanage-service/src/main/java/com/promanage/service/infrastructure/minio/MinioService.java`
- `promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java`
- `promanage-api/src/main/java/com/promanage/api/controller/SubscriptionController.java`
- `promanage-api/src/main/java/com/promanage/api/controller/AnalyticsController.java`
- `promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java`
- `promanage-service/src/test/java/com/promanage/service/impl/SubscriptionServiceImplTest.java`
- `promanage-service/src/test/java/com/promanage/service/impl/AnalyticsServiceImplTest.java`
- `promanage-service/src/test/java/com/promanage/service/impl/DocumentServiceImplTest.java`
- `promanage-api/src/test/java/com/promanage/api/controller/SubscriptionControllerContractTest.java`
- `promanage-api/src/test/java/com/promanage/api/controller/AnalyticsControllerContractTest.java`
- `promanage-api/src/test/java/com/promanage/api/controller/DocumentControllerContractTest.java`
- `promanage-service/src/main/java/com/promanage/service/service/IDocumentService.java`

### Task 1: Phase 9 - Subscription Persistence Hardening

**Files:**
- Create: `promanage-service/src/main/resources/db/migration/V1.0.7__create_subscription_and_attachment_tables.sql`
- Create: `promanage-service/src/main/java/com/promanage/service/mapper/SubscriptionMapper.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/entity/Subscription.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/service/impl/SubscriptionServiceImpl.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/SubscriptionServiceImplTest.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/SubscriptionControllerContractTest.java`

- [ ] **Step 1: Write failing tests for DB-backed subscription behavior**
```java
@Test
void shouldPersistAndQuerySubscriptions_whenCreateAndList() { ... }
@Test
void shouldRejectDelete_whenUserNotOwner() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-service,promanage-api -Dtest=SubscriptionServiceImplTest,SubscriptionControllerContractTest test`  
Expected: FAIL due to in-memory implementation not matching DB + ownership constraints.

- [ ] **Step 3: Implement migration + mapper + service rewrite**
```java
@Mapper
public interface SubscriptionMapper extends BaseMapper<Subscription> {}
```
```java
query.eq(Subscription::getUserId, userId).eq(Subscription::getDeleted, false);
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-service,promanage-api -Dtest=SubscriptionServiceImplTest,SubscriptionControllerContractTest test`  
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add promanage-service/src/main/resources/db/migration/V1.0.7__create_subscription_and_attachment_tables.sql promanage-service/src/main/java/com/promanage/service/entity/Subscription.java promanage-service/src/main/java/com/promanage/service/mapper/SubscriptionMapper.java promanage-service/src/main/java/com/promanage/service/service/impl/SubscriptionServiceImpl.java promanage-service/src/test/java/com/promanage/service/impl/SubscriptionServiceImplTest.java promanage-api/src/test/java/com/promanage/api/controller/SubscriptionControllerContractTest.java
git commit -m "feat(subscription): move subscription service to db-backed implementation"
```

### Task 2: Phase 9 - Analytics Contract and Metric Semantics

**Files:**
- Modify: `promanage-service/src/main/java/com/promanage/service/service/impl/AnalyticsServiceImpl.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/AnalyticsServiceImplTest.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/AnalyticsControllerContractTest.java`

- [ ] **Step 1: Write failing metric tests**
```java
@Test
void shouldReturnDashboardStats_whenProjectIdProvided() { ... }
@Test
void shouldReturnTestCaseReusabilityRate_whenTotalCasesPresent() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-service,promanage-api -Dtest=AnalyticsServiceImplTest,AnalyticsControllerContractTest test`  
Expected: FAIL on missing metric keys/value semantics.

- [ ] **Step 3: Implement metric aggregation**
```java
data.put("open_tasks", openTaskCount);
data.put("done_tasks", doneTaskCount);
data.put("reusable_rate", reusableRate);
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-service,promanage-api -Dtest=AnalyticsServiceImplTest,AnalyticsControllerContractTest test`  
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add promanage-service/src/main/java/com/promanage/service/service/impl/AnalyticsServiceImpl.java promanage-service/src/test/java/com/promanage/service/impl/AnalyticsServiceImplTest.java promanage-api/src/test/java/com/promanage/api/controller/AnalyticsControllerContractTest.java
git commit -m "feat(analytics): align service metrics with api contract semantics"
```

### Task 3: Phase 7 - Document Attachment Endpoints Completion

**Files:**
- Create: `promanage-service/src/main/java/com/promanage/service/entity/DocumentAttachment.java`
- Create: `promanage-service/src/main/java/com/promanage/service/mapper/DocumentAttachmentMapper.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/DocumentControllerContractTest.java`

- [ ] **Step 1: Write failing attachment endpoint tests**
```java
@Test
void shouldListAttachments_whenDocumentExists() { ... }
@Test
void shouldUploadAttachment_whenValidFile() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-api -Dtest=DocumentControllerContractTest test`  
Expected: FAIL because `/documents/{id}/attachments` not implemented.

- [ ] **Step 3: Implement attachment list/upload endpoints**
```java
@GetMapping("/documents/{documentId}/attachments")
@PostMapping("/documents/{documentId}/attachments")
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-api -Dtest=DocumentControllerContractTest test`  
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add promanage-service/src/main/java/com/promanage/service/entity/DocumentAttachment.java promanage-service/src/main/java/com/promanage/service/mapper/DocumentAttachmentMapper.java promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java promanage-api/src/test/java/com/promanage/api/controller/DocumentControllerContractTest.java
git commit -m "feat(document): add attachment list/upload endpoints"
```

### Task 4: Phase 8 - Real MinIO Upload/Download Flow

**Files:**
- Create: `promanage-service/src/main/java/com/promanage/service/infrastructure/minio/MinioService.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java`
- Modify: `promanage-api/src/main/resources/application.yml`
- Modify: `promanage-api/src/main/resources/application-dev.yml`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/DocumentServiceImplTest.java`

- [ ] **Step 1: Write failing MinIO behavior tests**
```java
@Test
void shouldCreateDocumentVersion_whenUploadSucceeds() { ... }
@Test
void shouldReturnPresignedUrl_forSecureDownload() { ... }
```

- [ ] **Step 2: Run tests to verify RED**
Run: `mvn -pl promanage-service -Dtest=DocumentServiceImplTest test`  
Expected: FAIL because current implementation uses placeholder file URL flow.

- [ ] **Step 3: Implement MinIO integration**
```java
String objectKey = minioService.upload(file.getInputStream(), file.getSize(), file.getContentType());
String presignedUrl = minioService.generatePresignedGetUrl(objectKey);
```

- [ ] **Step 4: Run tests to verify GREEN**
Run: `mvn -pl promanage-service -Dtest=DocumentServiceImplTest test`  
Expected: PASS.

- [ ] **Step 5: Commit**
```bash
git add promanage-service/src/main/java/com/promanage/service/infrastructure/minio/MinioService.java promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java promanage-api/src/main/resources/application.yml promanage-api/src/main/resources/application-dev.yml promanage-service/src/test/java/com/promanage/service/impl/DocumentServiceImplTest.java
git commit -m "feat(document): integrate minio upload and presigned download flow"
```

### Task 5: Phase 10 - Zombie Method Cleanup and Full Regression

**Files:**
- Modify: `promanage-service/src/main/java/com/promanage/service/service/IDocumentService.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java`
- Modify: `docs/TDD_FIX_DEVELOPMENT_PLAN.md`

- [ ] **Step 1: Write guard test (or grep gate) to prove method unused**
Run: `rg -n "getFolderTree\\(" promanage-api/src/main/java promanage-service/src/main/java`
Expected: only interface/impl references before cleanup.

- [ ] **Step 2: Remove method from interface and impl**
```java
// remove IDocumentService#getFolderTree
// remove DocumentServiceImpl#getFolderTree
```

- [ ] **Step 3: Compile + targeted + full regression**
Run: `mvn -pl promanage-service,promanage-api -DskipTests compile`  
Run: `mvn -pl promanage-service,promanage-api test`  
Expected: PASS.

- [ ] **Step 4: Update progress doc**
Mark Phase 9/10 completion and residual risk list in `docs/TDD_FIX_DEVELOPMENT_PLAN.md`.

- [ ] **Step 5: Commit**
```bash
git add promanage-service/src/main/java/com/promanage/service/service/IDocumentService.java promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java docs/TDD_FIX_DEVELOPMENT_PLAN.md
git commit -m "refactor(document): remove unused folder tree method and finalize phase10"
```

## Release Gate

- [ ] `mvn -pl promanage-service,promanage-api -DskipTests compile` passes
- [ ] `mvn -pl promanage-service,promanage-api test` passes
- [ ] New endpoints smoke-tested:
  - `/api/v1/subscriptions`
  - `/api/v1/analytics/dashboard`
  - `/api/v1/documents/{id}/attachments`
  - `/api/v1/documents/{id}/download-info`
- [ ] Flyway migration can run from clean DB without manual patch

## Risk Notes

- Current branch has many unstaged files; execute tasks in small commits to reduce merge risk.
- MinIO integration should be behind config flags for local fallback to avoid blocking full regression.

