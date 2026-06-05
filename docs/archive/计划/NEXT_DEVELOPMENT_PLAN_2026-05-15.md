---
kind: 工作
status: 进行中
updated: 2026-05-15
kanban_order: 4
---

# ProManage Backend Next Development Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Close the remaining backend PRD gaps after the workspace/versioning/sharing/notification baseline work, while restoring a reliable test gate before GitHub publication.

**Architecture:** Execute in small, independently verifiable slices. Start with test-environment stabilization, then harden existing P0 backend surfaces before adding new PRD features. Keep changes aligned with the current Spring Boot modular layout: API controllers in `promanage-api`, domain services and mappers in `promanage-service`, shared security and infrastructure support in `promanage-infrastructure`.

**Tech Stack:** Java 21, Spring Boot 3.5.x, Maven multi-module build, MyBatis-Plus, PostgreSQL/Flyway, Redis, WebSocket, MinIO, JUnit 5, Mockito.

---

## 1. Current Baseline

**Branch:** `feature/phase9-10-subscription-analytics-minio-cleanup`

**Recent relevant commits:**

- `03c46e6 docs: add project documentation archive and audit reports`
- `e140c82 feat: address PRD audit gaps - workspace, sharing, versioning, notifications, timeline`
- `3b064d6 feat(document): enforce mandatory version comment when content changes`

**Current verification:**

- `mvn -q -DskipTests package`: PASS
- `mvn -q test`: BLOCKED by Mockito inline Byte Buddy self-attach failure in the current local JDK/OS environment.

**Planning inputs:**

- PRD audit: `docs/reviews/PRD_IMPLEMENTATION_AUDIT_2026-05-15.md`
- Imported PRD: `docs/archive/imported/promanage-main/shared/product/ProManage_prd.md`
- Current documentation index: `docs/README.md`

## 2. Development Principles

1. Test stability is the first gate. Do not add broad feature work while `mvn test` is blocked by the environment.
2. Prefer hardening existing surfaces before creating parallel APIs.
3. Treat PRD completion as end-to-end backend behavior, not just entity/controller presence.
4. Preserve permission boundaries: project-level, folder-level, external share token, and current-user scoped workspace data must not leak across users or projects.
5. Commit by phase or coherent feature slice, with verification evidence in each commit message.

## 3. Scope

### In Scope

- Stabilize Mockito/JDK test execution.
- Complete P0 backend behavior around workspace aggregation, folder sharing, subscriptions/follows, and notification delivery.
- Add missing PRD backend surfaces for document preview, deep links, and richer impact analysis.
- Update API docs and review artifacts after each delivered phase.
- Prepare the branch for GitHub push and pull request.

### Out of Scope

- Frontend implementation.
- Production deployment.
- Replacing the current persistence stack.
- Building a full collaborative editor engine in this phase. The backend can expose autosave/conflict primitives, but live multi-cursor editing is out of scope unless separately planned.

## 4. Target Acceptance Criteria

- [ ] `mvn -q test` passes locally without manual JVM workarounds.
- [ ] `mvn -q -DskipTests package` continues to pass after each phase.
- [ ] Workspace endpoints return only data visible to the current user.
- [ ] Folder share permissions are enforced by document read/update paths, not only created as records.
- [ ] Subscription/feed behavior is backed by explicit follow/subscription domain data, not only project membership fallback.
- [ ] Notification rules affect actual delivery decisions, and at least one external delivery channel is implemented with failure isolation.
- [ ] Document preview API exists for supported content types and returns explicit unsupported responses for unsupported types.
- [ ] Document deep-link API supports stable anchors for heading/paragraph references.
- [ ] Change impact analysis includes test cases and explainable confidence metadata.
- [ ] API documentation and review notes are updated to match implemented behavior.

## 5. File Responsibility Map

### Test Stabilization

- Modify: `pom.xml`
- Potentially create: `promanage-infrastructure/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`
- Potentially create: `promanage-api/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`
- Potentially create: `promanage-service/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker`
- Inspect: `promanage-infrastructure/src/test/java/com/promanage/infrastructure/security/JwtAuthenticationFilterTest.java`
- Inspect: `promanage-infrastructure/src/test/java/com/promanage/infrastructure/filter/SecurityHeadersFilterTest.java`

### Workspace and Subscription Hardening

- Modify: `promanage-api/src/main/java/com/promanage/api/controller/WorkspaceController.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/controller/SubscriptionController.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/service/ISubscriptionService.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/service/impl/SubscriptionServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/entity/Subscription.java`
- Potentially create: `promanage-service/src/main/resources/db/migration/V1.0.12__create_content_follow_tables.sql`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/WorkspaceControllerTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/SubscriptionServiceImplTest.java`

### Folder Sharing Permission Closure

- Modify: `promanage-api/src/main/java/com/promanage/api/controller/FolderShareController.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/FolderShareServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/DocumentPermissionServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/PermissionServiceImpl.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/FolderShareServiceImplTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/DocumentPermissionServiceImplTest.java`

### Notification Delivery

- Modify: `promanage-api/src/main/java/com/promanage/api/controller/NotificationRuleController.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/INotificationRuleService.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/NotificationRuleServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/NotificationServiceImpl.java`
- Potentially create: `promanage-service/src/main/java/com/promanage/service/notification/NotificationDeliveryChannel.java`
- Potentially create: `promanage-service/src/main/java/com/promanage/service/notification/EmailNotificationDeliveryChannel.java`
- Potentially create: `promanage-service/src/main/java/com/promanage/service/notification/WebhookNotificationDeliveryChannel.java`
- Potentially create: `promanage-service/src/main/resources/db/migration/V1.0.13__add_notification_delivery_config.sql`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/NotificationServiceImplTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/NotificationRuleServiceImplTest.java`

### Document Preview and Deep Links

- Modify: `promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/service/IDocumentService.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java`
- Potentially create: `promanage-service/src/main/java/com/promanage/service/service/IDocumentPreviewService.java`
- Potentially create: `promanage-service/src/main/java/com/promanage/service/impl/DocumentPreviewServiceImpl.java`
- Potentially create: `promanage-service/src/main/java/com/promanage/service/entity/DocumentAnchor.java`
- Potentially create: `promanage-service/src/main/java/com/promanage/service/mapper/DocumentAnchorMapper.java`
- Potentially create: `promanage-service/src/main/resources/db/migration/V1.0.14__create_document_anchors_table.sql`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/DocumentControllerTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/DocumentPreviewServiceImplTest.java`

### Change Impact Analysis

- Modify: `promanage-service/src/main/java/com/promanage/service/impl/ChangeRequestServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/service/IChangeRequestService.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/controller/ChangeRequestController.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/entity/ChangeRequestImpact.java`
- Potentially create: `promanage-service/src/main/resources/db/migration/V1.0.15__enhance_change_impact_analysis.sql`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/ChangeRequestServiceImplTest.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/ChangeRequestControllerTest.java`

### Documentation and GitHub Readiness

- Modify: `docs/reviews/PRD_IMPLEMENTATION_AUDIT_2026-05-15.md`
- Modify: `docs/api/ProManage_API_Specification.yaml`
- Modify: `docs/plans/NEXT_DEVELOPMENT_PLAN_2026-05-15.md`
- Potentially create: `docs/reports/PRD_GAP_CLOSURE_REPORT_2026-05-15.md`

## 6. Execution Plan

### Phase 1: Restore the Full Test Gate

**Objective:** Make `mvn -q test` usable as the default local regression command.

#### Task 1.1: Confirm Mockito Failure Scope

- [ ] Run:

```bash
mvn -q test
```

Expected current result: failure in `promanage-infrastructure` with `Could not initialize inline Byte Buddy mock maker`.

- [ ] Inspect:

```bash
find . -path '*/mockito-extensions/*' -print
rg -n "mockito|byte-buddy|surefire|argLine|MockMaker" pom.xml promanage-api/pom.xml promanage-common/pom.xml promanage-dto/pom.xml promanage-infrastructure/pom.xml promanage-service/pom.xml
```

Expected current result: no project-level mock maker override and no dedicated Byte Buddy agent configuration.

#### Task 1.2: Add the Least-Invasive Mockito Configuration

- [ ] Prefer `mock-maker-subclass` if the failing tests do not require final/static mocking.
- [ ] Create test resource override files only in modules that need Mockito:

```text
promanage-infrastructure/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker
promanage-service/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker
promanage-api/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker
```

Expected file content:

```text
mock-maker-subclass
```

- [ ] If a test requires inline mocking, document the exact test and use a targeted surefire `argLine` with Byte Buddy agent instead of enabling inline globally without evidence.

#### Task 1.3: Prove the Gate

- [ ] Run the previously failing module:

```bash
mvn -q -pl promanage-infrastructure test
```

Expected result: PASS.

- [ ] Run all tests:

```bash
mvn -q test
```

Expected result: PASS.

- [ ] Commit:

```bash
git add pom.xml promanage-*/src/test/resources/mockito-extensions/org.mockito.plugins.MockMaker
git commit -m "test: stabilize mockito execution on local jdk"
```

### Phase 2: Close P0 Backend Behavior Gaps

**Objective:** Make existing P0 features enforce real backend semantics, not just expose records.

#### Task 2.1: Harden Workspace User Scoping

- [ ] Review `WorkspaceController.dashboard`, `pendingActions`, `recentDocuments`, `activityStream`, `myChangeRequests`, and `subscriptionFeed`.
- [ ] Add or update tests in `WorkspaceControllerTest` for:
  - current user sees own assigned tasks only
  - current user sees only own unread notifications
  - pending approvals are restricted to projects where the current user can approve
  - subscription feed excludes projects where the user is neither member nor follower
- [ ] Replace unscoped approval queries with permission-aware filters.
- [ ] Run:

```bash
mvn -q -pl promanage-api -Dtest=WorkspaceControllerTest test
```

Expected result: PASS.

#### Task 2.2: Convert Subscription Feed From Membership Fallback to Explicit Follow Data

- [ ] Design explicit follow records for project/document subscriptions.
- [ ] Add Flyway migration for follow tables, with indexes on `user_id`, target type, target id, and create time.
- [ ] Extend subscription service APIs to create, remove, and list content follows.
- [ ] Update `WorkspaceController.subscriptionFeed` to read explicit follows first.
- [ ] Keep project membership fallback only when no follow records exist, and document that behavior.
- [ ] Run:

```bash
mvn -q -pl promanage-service -Dtest=SubscriptionServiceImplTest test
mvn -q -pl promanage-api -Dtest=WorkspaceControllerTest test
```

Expected result: PASS.

#### Task 2.3: Enforce Folder Share Permissions in Document Access Paths

- [ ] Add service tests proving:
  - a user with folder `READ` share can read documents in that folder
  - a user with folder `READ` share cannot update documents
  - a user with folder `WRITE` share can update documents
  - expired shares are ignored
  - external share token access is read-only unless explicitly allowed by `permission_level`
- [ ] Integrate `FolderShareServiceImpl.hasFolderPermission` into document permission checks.
- [ ] Ensure project admins still pass existing project-level permission checks.
- [ ] Run:

```bash
mvn -q -pl promanage-service -Dtest=FolderShareServiceImplTest,DocumentPermissionServiceImplTest test
```

Expected result: PASS.

### Phase 3: Add Missing PRD Feature Surfaces

**Objective:** Implement the remaining high-value PRD backend capabilities with clear unsupported-state behavior.

#### Task 3.1: Document Preview API

- [ ] Add preview service interface and implementation for text-backed content types: `markdown`, `html`, `rich_text`, `text`.
- [ ] Return explicit unsupported result for binary formats until a conversion engine is selected.
- [ ] Add endpoint:

```http
GET /api/v1/documents/{documentId}/preview
```

Expected response fields:

```json
{
  "documentId": 1,
  "previewType": "HTML",
  "content": "<p>rendered content</p>",
  "supported": true,
  "reason": null
}
```

- [ ] Add tests for supported text preview and unsupported binary preview.
- [ ] Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentPreviewServiceImplTest test
mvn -q -pl promanage-api -Dtest=DocumentControllerTest test
```

Expected result: PASS.

#### Task 3.2: Document Deep Links

- [ ] Add `tb_document_anchor` migration with `document_id`, `anchor_key`, `anchor_type`, `source_text`, `line_number`, `created_at`.
- [ ] Generate anchors from headings for markdown/html content.
- [ ] Add endpoint:

```http
GET /api/v1/documents/{documentId}/anchors
GET /api/v1/documents/{documentId}/anchors/{anchorKey}
```

Expected behavior: stable anchor lookup returns document id, anchor key, type, display text, and approximate line number.

- [ ] Add tests for heading anchors, duplicate heading normalization, and missing anchor response.
- [ ] Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentAnchorServiceImplTest test
mvn -q -pl promanage-api -Dtest=DocumentControllerTest test
```

Expected result: PASS.

#### Task 3.3: External Notification Delivery

- [ ] Add notification delivery channel abstraction.
- [ ] Implement email delivery using existing `IEmailService` when enabled.
- [ ] Implement webhook delivery with timeout and failure isolation.
- [ ] Store delivery result metadata without blocking in-app notification persistence.
- [ ] Add tests proving failed external delivery does not prevent in-app notification creation.
- [ ] Run:

```bash
mvn -q -pl promanage-service -Dtest=NotificationServiceImplTest,NotificationRuleServiceImplTest test
```

Expected result: PASS.

### Phase 4: Improve Change Intelligence

**Objective:** Make impact analysis explainable and closer to PRD expectations while staying deterministic.

#### Task 4.1: Improve Impact Scoring Inputs

- [ ] Add tests for task dependency influence, document tag overlap, test case requirement/task relation, and confidence metadata.
- [ ] Replace `getChangeRequestTagIds` stub behavior with real tag extraction if change request tags exist in schema.
- [ ] If change request tags do not exist, document the limitation and use title/description keyword matching as a deterministic fallback.
- [ ] Add `analysisDetails` JSON with matched signals.
- [ ] Run:

```bash
mvn -q -pl promanage-service -Dtest=ChangeRequestServiceImplTest test
```

Expected result: PASS.

#### Task 4.2: Update Impact API Contract

- [ ] Ensure API response exposes entity type, confidence score, impact level, verification state, and analysis explanation.
- [ ] Add controller tests for impact analysis and validation endpoints.
- [ ] Run:

```bash
mvn -q -pl promanage-api -Dtest=ChangeRequestControllerTest test
```

Expected result: PASS.

### Phase 5: Documentation and GitHub Publication

**Objective:** Publish a verified, reviewable branch with explicit scope and residual gaps.

#### Task 5.1: Update Documentation

- [x] Update `docs/reviews/PRD_IMPLEMENTATION_AUDIT_2026-05-15.md` with a new "Post-Remediation Status" section.
- [x] Update `docs/api/ProManage_API_Specification.yaml` for new or changed endpoints.
- [x] Create `docs/reports/PRD_GAP_CLOSURE_REPORT_2026-05-15.md` with:
  - implemented gaps
  - remaining gaps
  - test evidence
  - known limitations

#### Task 5.2: Final Verification

- [x] Run:

```bash
mvn -q test
mvn -q -DskipTests package
git status --short
```

Expected result:

- tests pass
- package passes
- working tree clean after commit

Verification performed on 2026-05-15:

- `mvn -q clean test`: PASS (`670` tests, `0` failures, `0` errors, `117` skipped in fresh surefire reports)
- `mvn -q -DskipTests package`: PASS
- `git status --short`: not clean before commit, as expected while Phase 5 changes are still unstaged

#### Task 5.3: Push and Open PR

- [ ] Push branch:

```bash
git push -u origin feature/phase9-10-subscription-analytics-minio-cleanup
```

- [ ] Open GitHub PR with:
  - summary of PRD gap closure
  - verification commands and results
  - remaining product limitations
  - docs links

## 7. Risk Register

| Risk | Impact | Mitigation |
|---|---:|---|
| Mockito fix requires inline mocking for some tests | High | Start with subclass mock maker; only add Byte Buddy agent config for tests that prove they need inline mocking |
| Folder sharing conflicts with project-level RBAC | High | Keep project admin override; add explicit tests for share-only users and expired shares |
| Subscription entity currently means plan/subscription, not content follow | Medium | Introduce explicit follow model instead of overloading billing/subscription semantics |
| Webhook/email delivery slows notification creation | Medium | Make external delivery best-effort and failure-isolated |
| Document preview grows into full conversion pipeline | Medium | Support text formats first; return clear unsupported responses for binaries |
| Deep-link anchors become unstable after edits | Medium | Regenerate anchors on content update and keep deterministic slug rules |
| Impact analysis is still heuristic | Medium | Expose matched signals and confidence scores; avoid claiming AI/semantic intelligence |

## 8. Verification Matrix

| Area | Command | Required Result |
|---|---|---|
| Infrastructure tests | `mvn -q -pl promanage-infrastructure test` | PASS |
| API tests | `mvn -q -pl promanage-api test` | PASS |
| Service tests | `mvn -q -pl promanage-service test` | PASS |
| Full regression | `mvn -q test` | PASS |
| Build package | `mvn -q -DskipTests package` | PASS |
| Git hygiene | `git status --short` | Empty |

## 9. Commit Strategy

Use one commit per coherent phase:

1. `test: stabilize mockito execution on local jdk`
2. `feat(workspace): enforce scoped workspace and follow feeds`
3. `feat(documents): enforce folder shares in document permissions`
4. `feat(notifications): add external delivery channels`
5. `feat(documents): add preview and deep link APIs`
6. `feat(change): enrich impact analysis explanations`
7. `docs: update PRD gap closure evidence`

Each commit message should include:

- decision context
- constraint or confidence trailer
- tested commands
- `Co-authored-by: OmX <omx@oh-my-codex.dev>` if the repository hook requires it

## 10. Stop Conditions

Stop and reassess before continuing if:

- `mvn -q test` still fails after Mockito stabilization attempts.
- Folder share enforcement requires changing the public permission contract.
- A migration conflicts with existing production migration numbering.
- Notification delivery requires unavailable production credentials.
- Preview support requires introducing a heavy conversion dependency.

## 11. Recommended Next Action

Start with **Phase 1: Restore the Full Test Gate**. It is the dependency for all later work and the current known blocker to publishing a credible GitHub PR.
