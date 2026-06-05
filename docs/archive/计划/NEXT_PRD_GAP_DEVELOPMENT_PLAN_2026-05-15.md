---
kind: 工作
status: 待办
updated: 2026-05-26
---

# Remaining PRD Gap Development Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Close the remaining backend PRD gaps that still exist after the 2026-05-15 remediation branch: resumable upload/progress, binary preview, Elasticsearch search, collaboration primitives, Slack/Teams notification delivery, paragraph anchors, and richer recommendation semantics.

**Architecture:** Deliver in independent vertical slices with stable test gates after each slice. Keep the current Spring Boot multi-module layout: API controllers and DTOs in `promanage-api`, domain services, mappers, entities, and migrations in `promanage-service`, and shared infrastructure config in existing module boundaries. Prefer backend primitives and explicit unsupported states over overclaiming full product behavior.

**Tech Stack:** Java 21, Spring Boot 3.5.x, Maven multi-module build, MyBatis-Plus, PostgreSQL/Flyway, Redis, WebSocket, MinIO, Elasticsearch Java client/Spring Data Elasticsearch, JUnit 5, Mockito.

---

## 1. Current Baseline

**Branch:** `feature/phase9-10-subscription-analytics-minio-cleanup`

**Verified local state before this plan:**

- `git status --short --branch`: clean working tree on `feature/phase9-10-subscription-analytics-minio-cleanup`
- Fresh surefire report summary: `670` tests, `0` failures, `0` errors, `117` skipped
- Previous Phase 5 publication is still blocked by remote repository resolution: `https://github.com/0o0obbnn/promanage-backend.git` returns `Repository not found`

**Planning inputs:**

- PRD audit: `docs/reviews/PRD_IMPLEMENTATION_AUDIT_2026-05-15.md`
- Gap closure report: `docs/reports/PRD_GAP_CLOSURE_REPORT_2026-05-15.md`
- Remaining-gap inspection from current source tree

## 2. Remaining Gap Inventory

| Gap | Current Evidence | Target |
|---|---|---|
| Resumable/chunked upload and upload progress | Current document upload is plain multipart in `DocumentController.uploadDocument` and `DocumentServiceImpl.upload`; size validation exists but no upload session/chunk/progress model. | Add resumable upload sessions, chunk append/complete endpoints, progress query, and MinIO finalization. |
| Binary preview conversion | `DocumentPreviewServiceImpl` returns explicit unsupported responses for binary formats. | Add a conversion boundary for PDF/text extraction and Office conversion-ready metadata; keep unsupported for formats without converter support. |
| Elasticsearch-backed full-text search | `SearchServiceImpl` delegates to database mapper search. | Add document/task/project indexing and an Elasticsearch-backed query path with database fallback. |
| Collaborative editing primitives | Autosave exists, but no edit session, conflict token, document lock, or presence model. | Add backend edit-session primitives: lock/heartbeat/presence/version conflict checks. |
| Slack/Teams notification delivery | Notification delivery channels currently cover IN_APP/EMAIL/WEBHOOK; OpenAPI still lists Slack/Teams. | Add Slack and Teams webhook-style channels with per-rule endpoint config and failure isolation. |
| Paragraph-level anchors | `DocumentAnchorServiceImpl` generates heading anchors only. | Add paragraph anchors and stable anchor regeneration on content update. |
| Recommendation semantics | Related documents are tag-overlap based; impact analysis is deterministic heuristic. | Improve scoring metadata and recommendation reasons without claiming AI semantic search. |

## 3. Delivery Principles

1. Keep every phase independently shippable and reversible.
2. Add failing tests first for each behavior, then implement the minimum production code.
3. Do not introduce external service hard dependencies into default tests; use mocks/fakes and keep local `mvn -q clean test` green.
4. For Elasticsearch and external notifications, support graceful fallback when configuration is absent.
5. Preserve existing permission checks on every new endpoint.
6. Update `docs/api/ProManage_API_Specification.yaml` in the same phase that changes API contracts.

## 4. File Responsibility Map

### Upload Sessions and Progress

- Modify: `promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/request/StartUploadSessionRequest.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/request/CompleteUploadSessionRequest.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/response/UploadSessionResponse.java`
- Create: `promanage-service/src/main/java/com/promanage/service/entity/DocumentUploadSession.java`
- Create: `promanage-service/src/main/java/com/promanage/service/mapper/DocumentUploadSessionMapper.java`
- Create: `promanage-service/src/main/java/com/promanage/service/service/IDocumentUploadSessionService.java`
- Create: `promanage-service/src/main/java/com/promanage/service/impl/DocumentUploadSessionServiceImpl.java`
- Create: `promanage-service/src/main/resources/db/migration/V1.0.16__create_document_upload_sessions_table.sql`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/DocumentUploadSessionControllerTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/DocumentUploadSessionServiceImplTest.java`

### Binary Preview Conversion

- Modify: `promanage-service/src/main/java/com/promanage/service/impl/DocumentPreviewServiceImpl.java`
- Create: `promanage-service/src/main/java/com/promanage/service/preview/DocumentPreviewRenderer.java`
- Create: `promanage-service/src/main/java/com/promanage/service/preview/TextPreviewRenderer.java`
- Create: `promanage-service/src/main/java/com/promanage/service/preview/PdfPreviewRenderer.java`
- Create: `promanage-service/src/main/java/com/promanage/service/preview/UnsupportedPreviewRenderer.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/DocumentPreviewServiceImplTest.java`

### Elasticsearch Search

- Modify: `promanage-service/src/main/java/com/promanage/service/impl/SearchServiceImpl.java`
- Create: `promanage-service/src/main/java/com/promanage/service/search/SearchBackend.java`
- Create: `promanage-service/src/main/java/com/promanage/service/search/DatabaseSearchBackend.java`
- Create: `promanage-service/src/main/java/com/promanage/service/search/ElasticsearchSearchBackend.java`
- Create: `promanage-service/src/main/java/com/promanage/service/search/SearchIndexDocument.java`
- Create: `promanage-service/src/main/java/com/promanage/service/search/SearchIndexingService.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/TaskServiceImpl.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/SearchServiceImplTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/search/ElasticsearchSearchBackendTest.java`

### Collaboration Primitives

- Modify: `promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/request/StartEditSessionRequest.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/request/HeartbeatEditSessionRequest.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/response/EditSessionResponse.java`
- Create: `promanage-service/src/main/java/com/promanage/service/entity/DocumentEditSession.java`
- Create: `promanage-service/src/main/java/com/promanage/service/mapper/DocumentEditSessionMapper.java`
- Create: `promanage-service/src/main/java/com/promanage/service/service/IDocumentEditSessionService.java`
- Create: `promanage-service/src/main/java/com/promanage/service/impl/DocumentEditSessionServiceImpl.java`
- Create: `promanage-service/src/main/resources/db/migration/V1.0.17__create_document_edit_sessions_table.sql`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/DocumentEditSessionServiceImplTest.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/DocumentEditSessionControllerTest.java`

### Slack and Teams Delivery

- Modify: `promanage-service/src/main/java/com/promanage/service/entity/NotificationRule.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/NotificationRuleServiceImpl.java`
- Modify: `promanage-service/src/main/java/com/promanage/service/impl/NotificationServiceImpl.java`
- Create: `promanage-service/src/main/java/com/promanage/service/notification/SlackNotificationDeliveryChannel.java`
- Create: `promanage-service/src/main/java/com/promanage/service/notification/TeamsNotificationDeliveryChannel.java`
- Create: `promanage-service/src/main/resources/db/migration/V1.0.18__extend_notification_rule_delivery_config.sql`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/NotificationServiceImplTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/NotificationRuleServiceImplTest.java`

### Paragraph Anchors and Recommendation Metadata

- Modify: `promanage-service/src/main/java/com/promanage/service/impl/DocumentAnchorServiceImpl.java`
- Modify: `promanage-service/src/main/resources/db/migration/V1.0.14__create_document_anchors_table.sql` only if branch has not been published; otherwise create `V1.0.19__extend_document_anchor_types.sql`
- Modify: `promanage-service/src/main/java/com/promanage/service/service/impl/DocumentRelationServiceImpl.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/DocumentAnchorServiceImplTest.java`
- Test: `promanage-service/src/test/java/com/promanage/service/service/impl/DocumentRelationServiceImplTest.java`

### Documentation and Publication

- Modify: `docs/api/ProManage_API_Specification.yaml`
- Modify: `docs/reviews/PRD_IMPLEMENTATION_AUDIT_2026-05-15.md`
- Modify: `docs/reports/PRD_GAP_CLOSURE_REPORT_2026-05-15.md`
- Create: `docs/reports/REMAINING_PRD_GAP_CLOSURE_REPORT_2026-05-15.md`

## 5. Execution Plan

### Phase 0: Publication Blocker and Baseline

**Objective:** Make the current branch publishable before adding more work.

#### Task 0.1: Resolve GitHub remote

- [ ] Confirm current remote.

```bash
git remote -v
gh repo view 0o0obbnn/promanage-backend --json nameWithOwner,url
```

Expected current result: remote points at `https://github.com/0o0obbnn/promanage-backend.git`, and `gh repo view` fails until the repository is created or the remote is corrected.

- [ ] If the repo exists under a different owner/name, update origin.

```bash
git remote set-url origin <correct-repository-url>
git remote -v
```

Expected result: fetch and push URLs point at the reachable repository.

- [ ] If the repo does not exist, create it under the authenticated GitHub account.

```bash
gh repo create 0o0obbnn/promanage-backend --private --source=. --remote=origin
git remote -v
```

Expected result: `gh repo view 0o0obbnn/promanage-backend --json nameWithOwner,url` returns repository metadata.

#### Task 0.2: Re-run baseline gate

- [ ] Run full local verification.

```bash
mvn -q clean test
mvn -q -DskipTests package
ruby -rpsych -e 'Psych.load_file("docs/api/ProManage_API_Specification.yaml"); puts "openapi_yaml=ok"'
git status --short --branch
```

Expected result: Maven tests and package pass, OpenAPI YAML parses, and working tree is clean.

- [ ] Commit remote-only documentation if any changed.

```bash
git status --short
git log --oneline -5
```

Expected result: no new code changes are required for this task.

### Phase 1: Resumable Upload Sessions and Progress

**Objective:** Replace plain upload-only behavior with resumable upload primitives while keeping the existing multipart endpoint compatible.

#### Task 1.1: Add failing service tests for upload sessions

- [ ] Create `promanage-service/src/test/java/com/promanage/service/impl/DocumentUploadSessionServiceImplTest.java`.

Required test coverage:

```java
@DisplayName("startSession creates pending session with expected chunk count")
void startSession_createsPendingSession() {}

@DisplayName("appendChunk rejects duplicate chunk index")
void appendChunk_rejectsDuplicateChunkIndex() {}

@DisplayName("getProgress returns uploaded chunks and percentage")
void getProgress_returnsUploadedChunksAndPercentage() {}

@DisplayName("completeSession rejects incomplete upload")
void completeSession_rejectsIncompleteUpload() {}

@DisplayName("completeSession creates document after all chunks are uploaded")
void completeSession_createsDocument() {}
```

- [ ] Run the new test and verify it fails because the service does not exist.

```bash
mvn -q -pl promanage-service -Dtest=DocumentUploadSessionServiceImplTest test
```

Expected result: compilation failure for missing `DocumentUploadSessionServiceImpl`.

#### Task 1.2: Implement upload session persistence

- [ ] Add migration `promanage-service/src/main/resources/db/migration/V1.0.16__create_document_upload_sessions_table.sql`.

Required columns:

```sql
CREATE TABLE tb_document_upload_session (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL,
    folder_id BIGINT,
    filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(120),
    total_size BIGINT NOT NULL,
    chunk_size BIGINT NOT NULL,
    total_chunks INTEGER NOT NULL,
    uploaded_chunks INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    storage_key VARCHAR(500) NOT NULL,
    creator_id BIGINT NOT NULL,
    updater_id BIGINT,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_by BIGINT,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_upload_session_status CHECK (status IN ('PENDING', 'UPLOADING', 'COMPLETED', 'FAILED', 'CANCELLED'))
);
CREATE INDEX idx_document_upload_session_creator ON tb_document_upload_session(creator_id) WHERE deleted = FALSE;
CREATE INDEX idx_document_upload_session_status ON tb_document_upload_session(status) WHERE deleted = FALSE;
```

- [ ] Add entity and mapper:

```text
promanage-service/src/main/java/com/promanage/service/entity/DocumentUploadSession.java
promanage-service/src/main/java/com/promanage/service/mapper/DocumentUploadSessionMapper.java
```

- [ ] Implement service interface and service:

```text
promanage-service/src/main/java/com/promanage/service/service/IDocumentUploadSessionService.java
promanage-service/src/main/java/com/promanage/service/impl/DocumentUploadSessionServiceImpl.java
```

Required methods:

```java
DocumentUploadSession startSession(Long projectId, Long folderId, String filename,
        String contentType, long totalSize, long chunkSize, Long userId);
DocumentUploadSession appendChunk(Long sessionId, int chunkIndex, MultipartFile chunk, Long userId);
DocumentUploadSession getProgress(Long sessionId, Long userId);
Document completeSession(Long sessionId, Long userId);
void cancelSession(Long sessionId, Long userId);
```

#### Task 1.3: Add API endpoints

- [ ] Add DTOs:

```text
promanage-api/src/main/java/com/promanage/api/dto/request/StartUploadSessionRequest.java
promanage-api/src/main/java/com/promanage/api/dto/request/CompleteUploadSessionRequest.java
promanage-api/src/main/java/com/promanage/api/dto/response/UploadSessionResponse.java
```

- [ ] Add endpoints in `DocumentController`:

```http
POST /api/v1/projects/{projectId}/documents/upload-sessions
PUT /api/v1/documents/upload-sessions/{sessionId}/chunks/{chunkIndex}
GET /api/v1/documents/upload-sessions/{sessionId}
POST /api/v1/documents/upload-sessions/{sessionId}/complete
DELETE /api/v1/documents/upload-sessions/{sessionId}
```

- [ ] Add controller tests in `DocumentUploadSessionControllerTest`.

Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentUploadSessionServiceImplTest test
mvn -q -pl promanage-api -Dtest=DocumentUploadSessionControllerTest test
```

Expected result: PASS.

- [ ] Commit.

```bash
git add promanage-api/src/main/java/com/promanage/api/dto/request/StartUploadSessionRequest.java \
        promanage-api/src/main/java/com/promanage/api/dto/request/CompleteUploadSessionRequest.java \
        promanage-api/src/main/java/com/promanage/api/dto/response/UploadSessionResponse.java \
        promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java \
        promanage-service/src/main/java/com/promanage/service/entity/DocumentUploadSession.java \
        promanage-service/src/main/java/com/promanage/service/mapper/DocumentUploadSessionMapper.java \
        promanage-service/src/main/java/com/promanage/service/service/IDocumentUploadSessionService.java \
        promanage-service/src/main/java/com/promanage/service/impl/DocumentUploadSessionServiceImpl.java \
        promanage-service/src/main/resources/db/migration/V1.0.16__create_document_upload_sessions_table.sql \
        promanage-api/src/test/java/com/promanage/api/controller/DocumentUploadSessionControllerTest.java \
        promanage-service/src/test/java/com/promanage/service/impl/DocumentUploadSessionServiceImplTest.java
git commit -m "feat(documents): add resumable upload sessions"
```

### Phase 2: Binary Preview Rendering Boundary

**Objective:** Support safe binary preview where practical and preserve explicit unsupported responses where conversion is not available.

#### Task 2.1: Split preview rendering strategy

- [ ] Write failing tests in `DocumentPreviewServiceImplTest` for:
  - markdown preview still renders HTML
  - text preview still escapes content
  - pdf content type routes to `PdfPreviewRenderer`
  - unsupported Office content returns `supported=false` with reason containing the content type

Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentPreviewServiceImplTest test
```

Expected result before implementation: FAIL for missing renderer classes.

- [ ] Create renderer interface and implementations:

```java
public interface DocumentPreviewRenderer {
    boolean supports(String normalizedContentType);
    IDocumentPreviewService.PreviewResult render(Document document);
}
```

Files:

```text
promanage-service/src/main/java/com/promanage/service/preview/DocumentPreviewRenderer.java
promanage-service/src/main/java/com/promanage/service/preview/TextPreviewRenderer.java
promanage-service/src/main/java/com/promanage/service/preview/PdfPreviewRenderer.java
promanage-service/src/main/java/com/promanage/service/preview/UnsupportedPreviewRenderer.java
```

#### Task 2.2: Preserve unsupported-state honesty

- [ ] Implement PDF renderer as metadata/text-extraction boundary only. Do not claim full visual conversion unless a converter dependency is added.

Expected response for PDF without converter:

```json
{
  "documentId": 1,
  "previewType": "PDF_METADATA",
  "content": null,
  "supported": false,
  "reason": "PDF preview converter is not configured"
}
```

- [ ] Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentPreviewServiceImplTest test
mvn -q -pl promanage-api -Dtest=DocumentControllerTest test
```

Expected result: PASS.

- [ ] Commit.

```bash
git add promanage-service/src/main/java/com/promanage/service/preview \
        promanage-service/src/main/java/com/promanage/service/impl/DocumentPreviewServiceImpl.java \
        promanage-service/src/test/java/com/promanage/service/impl/DocumentPreviewServiceImplTest.java
git commit -m "feat(documents): add preview renderer boundary"
```

### Phase 3: Elasticsearch Search With Database Fallback

**Objective:** Add a real Elasticsearch-backed search path without making local tests or default startup depend on a live Elasticsearch server.

#### Task 3.1: Add search backend abstraction

- [ ] Create:

```text
promanage-service/src/main/java/com/promanage/service/search/SearchBackend.java
promanage-service/src/main/java/com/promanage/service/search/DatabaseSearchBackend.java
promanage-service/src/main/java/com/promanage/service/search/ElasticsearchSearchBackend.java
promanage-service/src/main/java/com/promanage/service/search/SearchIndexDocument.java
promanage-service/src/main/java/com/promanage/service/search/SearchIndexingService.java
```

- [ ] Required interface:

```java
public interface SearchBackend {
    PageResult<ISearchService.SearchResult> globalSearch(String keyword, String types,
            List<Long> projectIds, Integer page, Integer pageSize);
    PageResult<ISearchService.SearchResult> searchDocuments(String keyword, Long projectId,
            Integer page, Integer pageSize);
    boolean isAvailable();
}
```

- [ ] Write tests:

```text
promanage-service/src/test/java/com/promanage/service/impl/SearchServiceImplTest.java
promanage-service/src/test/java/com/promanage/service/search/ElasticsearchSearchBackendTest.java
```

Expected behavior:

- Elasticsearch backend used when enabled and available.
- Database backend used when Elasticsearch is disabled/unavailable.
- Search result permission/project filters remain applied.

Run:

```bash
mvn -q -pl promanage-service -Dtest=SearchServiceImplTest,ElasticsearchSearchBackendTest test
```

Expected result: PASS.

#### Task 3.2: Add indexing hooks

- [ ] Add indexing calls after document create/update/delete and task create/update/delete:

```text
promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java
promanage-service/src/main/java/com/promanage/service/impl/TaskServiceImpl.java
```

- [ ] Indexing failures must be logged and isolated from business persistence.

Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentServiceImplTest,TaskServiceImplTest,SearchServiceImplTest test
```

Expected result: PASS.

- [ ] Commit.

```bash
git add promanage-service/src/main/java/com/promanage/service/search \
        promanage-service/src/main/java/com/promanage/service/impl/SearchServiceImpl.java \
        promanage-service/src/main/java/com/promanage/service/impl/DocumentServiceImpl.java \
        promanage-service/src/main/java/com/promanage/service/impl/TaskServiceImpl.java \
        promanage-service/src/test/java/com/promanage/service/impl/SearchServiceImplTest.java \
        promanage-service/src/test/java/com/promanage/service/search/ElasticsearchSearchBackendTest.java
git commit -m "feat(search): add elasticsearch backend with database fallback"
```

### Phase 4: Collaboration Primitives

**Objective:** Provide backend primitives for safe online editing without claiming a full collaborative editor.

#### Task 4.1: Add edit session model

- [ ] Add migration `V1.0.17__create_document_edit_sessions_table.sql`.

Required model:

```sql
CREATE TABLE tb_document_edit_session (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    base_version BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    last_heartbeat_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    creator_id BIGINT NOT NULL,
    updater_id BIGINT,
    deleted BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 1,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_document_edit_session_status CHECK (status IN ('ACTIVE', 'EXPIRED', 'CLOSED'))
);
CREATE INDEX idx_document_edit_session_document ON tb_document_edit_session(document_id) WHERE deleted = FALSE;
CREATE INDEX idx_document_edit_session_user ON tb_document_edit_session(user_id) WHERE deleted = FALSE;
```

- [ ] Create service and tests:

```text
promanage-service/src/main/java/com/promanage/service/entity/DocumentEditSession.java
promanage-service/src/main/java/com/promanage/service/mapper/DocumentEditSessionMapper.java
promanage-service/src/main/java/com/promanage/service/service/IDocumentEditSessionService.java
promanage-service/src/main/java/com/promanage/service/impl/DocumentEditSessionServiceImpl.java
promanage-service/src/test/java/com/promanage/service/impl/DocumentEditSessionServiceImplTest.java
```

Required tests:

- start session records base version
- heartbeat extends expiry
- stale base version is reported as conflict
- expired sessions are not returned as active presence

Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentEditSessionServiceImplTest test
```

Expected result: PASS.

#### Task 4.2: Expose edit session API

- [ ] Add endpoints:

```http
POST /api/v1/documents/{documentId}/edit-sessions
PUT /api/v1/documents/{documentId}/edit-sessions/{sessionId}/heartbeat
GET /api/v1/documents/{documentId}/edit-sessions
DELETE /api/v1/documents/{documentId}/edit-sessions/{sessionId}
```

- [ ] Add DTOs and controller tests:

```text
promanage-api/src/main/java/com/promanage/api/dto/request/StartEditSessionRequest.java
promanage-api/src/main/java/com/promanage/api/dto/request/HeartbeatEditSessionRequest.java
promanage-api/src/main/java/com/promanage/api/dto/response/EditSessionResponse.java
promanage-api/src/test/java/com/promanage/api/controller/DocumentEditSessionControllerTest.java
```

Run:

```bash
mvn -q -pl promanage-api -Dtest=DocumentEditSessionControllerTest test
```

Expected result: PASS.

- [ ] Commit.

```bash
git add promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java \
        promanage-api/src/main/java/com/promanage/api/dto/request/StartEditSessionRequest.java \
        promanage-api/src/main/java/com/promanage/api/dto/request/HeartbeatEditSessionRequest.java \
        promanage-api/src/main/java/com/promanage/api/dto/response/EditSessionResponse.java \
        promanage-api/src/test/java/com/promanage/api/controller/DocumentEditSessionControllerTest.java \
        promanage-service/src/main/java/com/promanage/service/entity/DocumentEditSession.java \
        promanage-service/src/main/java/com/promanage/service/mapper/DocumentEditSessionMapper.java \
        promanage-service/src/main/java/com/promanage/service/service/IDocumentEditSessionService.java \
        promanage-service/src/main/java/com/promanage/service/impl/DocumentEditSessionServiceImpl.java \
        promanage-service/src/main/resources/db/migration/V1.0.17__create_document_edit_sessions_table.sql \
        promanage-service/src/test/java/com/promanage/service/impl/DocumentEditSessionServiceImplTest.java
git commit -m "feat(documents): add edit session primitives"
```

### Phase 5: Slack and Teams Notification Channels

**Objective:** Close the PRD external collaboration-channel gap while preserving failure isolation.

#### Task 5.1: Extend notification delivery config

- [ ] Add migration `V1.0.18__extend_notification_rule_delivery_config.sql`.

Required columns:

```sql
ALTER TABLE tb_notification_rules ADD COLUMN IF NOT EXISTS delivery_endpoint VARCHAR(512);
ALTER TABLE tb_notification_rules ADD COLUMN IF NOT EXISTS delivery_secret_ref VARCHAR(255);
ALTER TABLE tb_notification_rules ADD COLUMN IF NOT EXISTS retry_enabled BOOLEAN NOT NULL DEFAULT FALSE;
COMMENT ON COLUMN tb_notification_rules.delivery_endpoint IS 'External channel endpoint for WEBHOOK, SLACK, or TEAMS';
COMMENT ON COLUMN tb_notification_rules.delivery_secret_ref IS 'Secret reference for external channel signing/token lookup';
```

- [ ] Update allowed channels in service validation to include `SLACK` and `TEAMS`.

Files:

```text
promanage-service/src/main/java/com/promanage/service/entity/NotificationRule.java
promanage-service/src/main/java/com/promanage/service/impl/NotificationRuleServiceImpl.java
```

#### Task 5.2: Implement Slack and Teams channels

- [ ] Create:

```text
promanage-service/src/main/java/com/promanage/service/notification/SlackNotificationDeliveryChannel.java
promanage-service/src/main/java/com/promanage/service/notification/TeamsNotificationDeliveryChannel.java
```

Required behavior:

- Return failure result if endpoint is blank.
- POST JSON payload with title/content/userId.
- Catch all transport exceptions and return `DeliveryResult.failure`.
- Never throw to `NotificationServiceImpl`.

- [ ] Update tests:

```bash
mvn -q -pl promanage-service -Dtest=NotificationServiceImplTest,NotificationRuleServiceImplTest test
```

Expected result: PASS.

- [ ] Commit.

```bash
git add promanage-service/src/main/java/com/promanage/service/entity/NotificationRule.java \
        promanage-service/src/main/java/com/promanage/service/impl/NotificationRuleServiceImpl.java \
        promanage-service/src/main/java/com/promanage/service/notification/SlackNotificationDeliveryChannel.java \
        promanage-service/src/main/java/com/promanage/service/notification/TeamsNotificationDeliveryChannel.java \
        promanage-service/src/main/resources/db/migration/V1.0.18__extend_notification_rule_delivery_config.sql \
        promanage-service/src/test/java/com/promanage/service/impl/NotificationServiceImplTest.java \
        promanage-service/src/test/java/com/promanage/service/impl/NotificationRuleServiceImplTest.java
git commit -m "feat(notifications): add slack and teams delivery channels"
```

### Phase 6: Paragraph Anchors and Recommendation Reason Metadata

**Objective:** Improve deep links and recommendation explainability without adding a heavy semantic engine.

#### Task 6.1: Add paragraph anchors

- [ ] Add migration if `V1.0.14` has already shipped:

```sql
ALTER TABLE tb_document_anchor DROP CONSTRAINT IF EXISTS chk_document_anchor_type;
ALTER TABLE tb_document_anchor
    ADD CONSTRAINT chk_document_anchor_type CHECK (anchor_type IN ('HEADING', 'PARAGRAPH'));
```

Use filename:

```text
promanage-service/src/main/resources/db/migration/V1.0.19__extend_document_anchor_types.sql
```

- [ ] Update `DocumentAnchorServiceImpl` to generate paragraph anchors for non-empty paragraph blocks.

Required anchor keys:

```text
heading: introduction
paragraph: p-1, p-2, p-3
```

- [ ] Tests:

```bash
mvn -q -pl promanage-service -Dtest=DocumentAnchorServiceImplTest test
```

Expected result: PASS for heading anchors, duplicate headings, paragraph anchors, and missing anchor behavior.

#### Task 6.2: Add recommendation reasons

- [ ] Extend `DocumentRelationResponse` or add a recommendation-specific response field for reason metadata.

Required response data:

```json
{
  "relationType": "RELATED",
  "description": "基于共享标签推荐",
  "recommendationReason": {
    "algorithm": "tag_overlap",
    "matchedSignals": ["tag:api", "tag:backend"],
    "confidenceScore": 0.6
  }
}
```

- [ ] Update:

```text
promanage-service/src/main/java/com/promanage/service/service/impl/DocumentRelationServiceImpl.java
promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java
promanage-api/src/test/java/com/promanage/api/controller/DocumentControllerTest.java
promanage-service/src/test/java/com/promanage/service/service/impl/DocumentRelationServiceImplTest.java
```

Run:

```bash
mvn -q -pl promanage-service -Dtest=DocumentAnchorServiceImplTest,DocumentRelationServiceImplTest test
mvn -q -pl promanage-api -Dtest=DocumentControllerTest test
```

Expected result: PASS.

- [ ] Commit.

```bash
git add promanage-service/src/main/resources/db/migration/V1.0.19__extend_document_anchor_types.sql \
        promanage-service/src/main/java/com/promanage/service/impl/DocumentAnchorServiceImpl.java \
        promanage-service/src/main/java/com/promanage/service/service/impl/DocumentRelationServiceImpl.java \
        promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java \
        promanage-api/src/test/java/com/promanage/api/controller/DocumentControllerTest.java \
        promanage-service/src/test/java/com/promanage/service/impl/DocumentAnchorServiceImplTest.java \
        promanage-service/src/test/java/com/promanage/service/service/impl/DocumentRelationServiceImplTest.java
git commit -m "feat(documents): add paragraph anchors and recommendation reasons"
```

### Phase 7: Documentation, Verification, and PR

**Objective:** Make the branch reviewable with explicit evidence and residual limitations.

#### Task 7.1: Update documentation

- [ ] Update OpenAPI:

```text
docs/api/ProManage_API_Specification.yaml
```

Required API additions:

- upload session endpoints
- edit session endpoints
- Slack/Teams notification channels
- paragraph anchor response shape
- recommendation reason metadata

- [ ] Update review artifacts:

```text
docs/reviews/PRD_IMPLEMENTATION_AUDIT_2026-05-15.md
docs/reports/PRD_GAP_CLOSURE_REPORT_2026-05-15.md
docs/reports/REMAINING_PRD_GAP_CLOSURE_REPORT_2026-05-15.md
```

Required report sections:

- implemented gaps
- intentionally deferred gaps
- verification commands and results
- external dependency assumptions

#### Task 7.2: Final verification

- [ ] Run:

```bash
mvn -q clean test
mvn -q -DskipTests package
ruby -rpsych -e 'Psych.load_file("docs/api/ProManage_API_Specification.yaml"); puts "openapi_yaml=ok"'
git status --short
```

Expected result:

- tests pass
- package passes
- OpenAPI parses
- working tree clean after commit

- [ ] Commit docs.

```bash
git add docs/api/ProManage_API_Specification.yaml \
        docs/reviews/PRD_IMPLEMENTATION_AUDIT_2026-05-15.md \
        docs/reports/PRD_GAP_CLOSURE_REPORT_2026-05-15.md \
        docs/reports/REMAINING_PRD_GAP_CLOSURE_REPORT_2026-05-15.md
git commit -m "docs: update remaining PRD gap closure evidence"
```

#### Task 7.3: Push and open PR

- [ ] Push branch.

```bash
git push -u origin feature/phase9-10-subscription-analytics-minio-cleanup
```

Expected result: branch pushed successfully.

- [ ] Create PR.

```bash
gh pr create \
  --title "Close remaining ProManage backend PRD gaps" \
  --body-file docs/reports/REMAINING_PRD_GAP_CLOSURE_REPORT_2026-05-15.md
```

Expected result: PR URL returned.

## 6. Verification Matrix

| Area | Command | Required Result |
|---|---|---|
| Upload sessions | `mvn -q -pl promanage-service -Dtest=DocumentUploadSessionServiceImplTest test` | PASS |
| Upload API | `mvn -q -pl promanage-api -Dtest=DocumentUploadSessionControllerTest test` | PASS |
| Preview renderers | `mvn -q -pl promanage-service -Dtest=DocumentPreviewServiceImplTest test` | PASS |
| Search backend | `mvn -q -pl promanage-service -Dtest=SearchServiceImplTest,ElasticsearchSearchBackendTest test` | PASS |
| Edit sessions | `mvn -q -pl promanage-service -Dtest=DocumentEditSessionServiceImplTest test` | PASS |
| Edit API | `mvn -q -pl promanage-api -Dtest=DocumentEditSessionControllerTest test` | PASS |
| Notifications | `mvn -q -pl promanage-service -Dtest=NotificationServiceImplTest,NotificationRuleServiceImplTest test` | PASS |
| Anchors/recommendations | `mvn -q -pl promanage-service -Dtest=DocumentAnchorServiceImplTest,DocumentRelationServiceImplTest test` | PASS |
| Full regression | `mvn -q clean test` | PASS |
| Package | `mvn -q -DskipTests package` | PASS |
| OpenAPI | `ruby -rpsych -e 'Psych.load_file("docs/api/ProManage_API_Specification.yaml")'` | PASS |

## 7. Commit Strategy

Use one commit per phase:

1. `feat(documents): add resumable upload sessions`
2. `feat(documents): add preview renderer boundary`
3. `feat(search): add elasticsearch backend with database fallback`
4. `feat(documents): add edit session primitives`
5. `feat(notifications): add slack and teams delivery channels`
6. `feat(documents): add paragraph anchors and recommendation reasons`
7. `docs: update remaining PRD gap closure evidence`

Each commit message should include:

- decision context
- tested commands
- residual limitations if any

## 8. Stop Conditions

Stop and reassess before continuing if:

- `mvn -q clean test` fails on the starting baseline.
- GitHub remote remains unresolved after Phase 0.
- Elasticsearch integration requires a live service for default unit tests.
- Binary preview requires a heavy converter dependency that materially changes deployment footprint.
- Collaboration primitives require frontend protocol decisions beyond lock/heartbeat/presence/conflict metadata.
- Flyway migration numbering conflicts with already-pushed commits.

## 9. Recommended Execution Order

1. Phase 0 first, because publication is currently blocked and branch reviewability matters.
2. Phase 1 next, because upload progress/resumable upload is a concrete backend PRD gap with clear API scope.
3. Phase 4 can run in parallel with Phase 2 after Phase 0 if using subagents, because edit sessions and preview renderers touch mostly separate files.
4. Phase 3 should be isolated because Elasticsearch introduces the highest external dependency risk.
5. Phase 7 only after all selected feature phases pass the full regression gate.
