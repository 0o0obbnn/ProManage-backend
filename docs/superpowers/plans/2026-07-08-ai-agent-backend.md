# AI Agent Backend Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the AI Agent backend APIs and data models for automated test case generation and review, integrating with LangGraph, ensuring full adherence to `AI-Agent-数据模型设计.md` and `AI-Agent-API设计.md`.

**Architecture:** Create new tracking tables (`tb_ai_thread_metadata`, `tb_ai_feedback`, etc.) keeping AI state isolated from core business models until human approval. Extend existing DTOs for `tb_test_case` with AI-related fields. Implement `AIGenerationController` to handle user actions, and provide callbacks for LangGraph. Use `Job.payload` to store JSON-serialized AI config.

**Tech Stack:** Spring Boot 3.5, MyBatis-Plus, PostgreSQL, Flyway, Java 17+

---

## Verification Plan & Acceptance Criteria
> [!IMPORTANT]
> The following criteria must be met before this implementation is considered complete:
> 1. **Compilation & Tests**: The backend must compile without errors (`./mvnw clean compile`). All existing and new unit tests must pass (`./mvnw test`).
> 2. **Flyway Migration**: The database must migrate cleanly upon application startup.
> 3. **Rule #5 Compliance**: The 5 locations must be updated simultaneously: DDL, Data Dictionary, OpenAPI (`openapi.yaml`), Permission Registry, and Frontend Types (`pnpm gen:api`).
> 4. **No N+1 / SubList**: Code logic must strictly adhere to the project's foundational rules (e.g., paging in DB, no N+1).

---

### Task 1: Database Migration (DDL)

**Files:**
- Create: `promanage-service/src/main/resources/db/migration/V2.0.26__ai_agent_init.sql`
- Create: `promanage-service/src/main/resources/db/migration/V2.0.26__rollback.sql`

- [ ] **Step 1: Write the Flyway migration script**
  Create `V2.0.26__ai_agent_init.sql` with tables: `tb_ai_thread_metadata`, `tb_ai_feedback`, `tb_llm_call_log`, `tb_llm_quota`, and permission inserts for `ai:generate`, `ai:review`, `ai:view-log`, `ai:manage-quota`.
- [ ] **Step 2: Write the Flyway rollback script**
  Create `V2.0.26__rollback.sql` to drop the above tables and delete the permissions.
- [ ] **Step 3: Commit**
  ```bash
  git add promanage-service/src/main/resources/db/migration/
  git commit -m "feat: add ai agent db migration scripts"
  ```

### Task 2: Data Model Entities & Mappers

**Files:**
- Create: `promanage-service/src/main/java/com/promanage/service/entity/AiThreadMetadata.java`
- Create: `promanage-service/src/main/java/com/promanage/service/entity/AiFeedback.java`
- Create: `promanage-service/src/main/java/com/promanage/service/entity/LlmCallLog.java`
- Create: `promanage-service/src/main/java/com/promanage/service/entity/LlmQuota.java`
- Create: `promanage-service/src/main/java/com/promanage/service/mapper/AiThreadMetadataMapper.java` (and similar for others)

- [ ] **Step 1: Create entities**
  Create the 4 entities extending `BaseEntity` (where applicable) matching the DB schema. Use `@TableName` and `@TableField`.
- [ ] **Step 2: Create mappers**
  Create MyBatis-Plus `BaseMapper` interfaces for the 4 entities.
- [ ] **Step 3: Commit**
  ```bash
  git add promanage-service/src/main/java/com/promanage/service/entity/
  git add promanage-service/src/main/java/com/promanage/service/mapper/
  git commit -m "feat: add ai agent entities and mappers"
  ```

### Task 3: API DTOs

**Files:**
- Modify: `promanage-api/src/main/java/com/promanage/api/dto/request/CreateTestCaseRequest.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/dto/request/UpdateTestCaseRequest.java`
- Modify: `promanage-api/src/main/java/com/promanage/api/dto/response/TestCaseResponse.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/request/AIGenerationRequest.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/request/ReviewDecisionRequest.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/response/AIGenerationResponse.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/response/ReviewDecisionResponse.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/response/AIGenerationTaskResponse.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/response/ReviewQueueResponse.java`

- [ ] **Step 1: Update TestCase DTOs**
  Add `source`, `reviewStatus`, `engineType`, `aiConfidence` to `CreateTestCaseRequest`, `UpdateTestCaseRequest` (with `reviewerId`), and `TestCaseResponse`. Use appropriate validation annotations.
- [ ] **Step 2: Create AI Generation DTOs**
  Implement `AIGenerationRequest` (including nested `AIGenerationConfig`), `AIGenerationResponse`, `ReviewDecisionRequest`, `ReviewDecisionResponse`, `AIGenerationTaskResponse` (including nested `CoverageMetrics`), `ReviewQueueResponse`.
- [ ] **Step 3: Commit**
  ```bash
  git add promanage-api/src/main/java/com/promanage/api/dto/
  git commit -m "feat: add and update ai agent dtos"
  ```

### Task 4: AI Agent Service

**Files:**
- Create: `promanage-service/src/main/java/com/promanage/service/IAiAgentService.java`
- Create: `promanage-service/src/main/java/com/promanage/service/impl/AiAgentServiceImpl.java`

- [ ] **Step 1: Write IAiAgentService interface**
  Define methods for `generateTestCases`, `submitReviewDecision`, `cancelGeneration`, `getGenerationStatus`, `getReviewQueue`, `saveFeedback`, `reportProgress`.
- [ ] **Step 2: Implement AiAgentServiceImpl**
  Implement the interface. Ensure `@Transactional(rollbackFor = Exception.class)`. Add external calls to LangGraph service (mocked or actual WebClient implementation). Enforce multi-tenancy `organization_id` checks. Make sure the AI `config` is serialized into a JSON string and saved into the existing `Job.payload` field.
- [ ] **Step 3: Commit**
  ```bash
  git add promanage-service/src/main/java/com/promanage/service/
  git commit -m "feat: implement ai agent service"
  ```

### Task 5: AI Agent Controller

**Files:**
- Create: `promanage-api/src/main/java/com/promanage/api/controller/AIGenerationController.java`

- [ ] **Step 1: Implement AIGenerationController**
  Create the controller mapped to `/api/v1/ai/test-cases`. Implement the 5 endpoints (`POST /generate`, `POST /{threadId}/review`, `POST /{threadId}/cancel`, `GET /jobs/{jobId}`, `GET /review-queue`). Include the Agent -> Java callback endpoints (`POST /feedback`, `POST /jobs/{jobId}/events`) if grouped here, or in respective controllers. Add appropriate `@PreAuthorize` tags for permissions.
- [ ] **Step 2: Commit**
  ```bash
  git add promanage-api/src/main/java/com/promanage/api/controller/
  git commit -m "feat: add ai agent controller endpoints"
  ```

### Task 6: Contract and Registry Updates (Rule #5 Compliance)

**Files:**
- Modify: `docs/current/03-shared-contract/openapi.yaml`
- Modify: `docs/current/03-shared-contract/PERMISSION_REGISTRY.md`
- Modify: `docs/current/03-shared-contract/ENUM_REGISTRY.md`
- Modify: `docs/current/03-shared-contract/ERROR_CODES.md`
- Frontend: `promanage-frontend-react/src/api/generated/api-types.ts`

- [ ] **Step 1: Update API Contract**
  Add the new AI Agent endpoints and schemas to `openapi.yaml`.
- [ ] **Step 2: Update Registries**
  Add `ai:generate`, `ai:review`, `ai:view-log`, `ai:manage-quota` to `PERMISSION_REGISTRY.md`. Add `TestCaseSource`, `ReviewStatus`, `EngineType` to `ENUM_REGISTRY.md`. Add the 700x AI error codes to `ERROR_CODES.md`.
- [ ] **Step 3: Regenerate Frontend Types**
  Convert `openapi.yaml` to `openapi.json` (if necessary) and run `pnpm gen:api` inside `promanage-frontend-react` to ensure TypeScript types are synchronized.
- [ ] **Step 4: Commit**
  ```bash
  git add docs/current/03-shared-contract/
  git add promanage-frontend-react/
  git commit -m "docs: update shared contracts and frontend types for ai agent"
  ```
