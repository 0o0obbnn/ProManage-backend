---
kind: 工作
status: 待办
updated: 2026-05-15
---

# ProManage Backend — TDD 修复开发计划

## Context

审计报告（`docs/REQUIREMENTS_VS_IMPLEMENTATION_AUDIT.md`）发现 1 个 CRITICAL、12 个 HIGH、9 个 MEDIUM、1 个 LOW 问题。本计划基于审计结果，采用 TDD 模式逐项修复，确保每个修复都有测试覆盖。

**技术栈**: Spring Boot 3.5.6 / Java 21 / MyBatis Plus 3.5.9 / PostgreSQL / JUnit 5 / Mockito 5.11 / AssertJ / Testcontainers

**现有测试模式**: `@ExtendWith(MockitoExtension.class)` + `@Mock` + `@InjectMocks` + Given/When/Then 注释 + `shouldBehavior_whenScenario_expectedResult()` 命名

---

## Phase 0: C1 修复 — DocumentPermissionService 循环依赖（0.5 天）

**问题**: `DocumentPermissionService.getDocumentWithoutView()` 无条件抛异常，阻塞所有文档权限校验

**TDD 步骤**:

1. **RED** — 为 `DocumentPermissionService` 编写测试
   - 文件: `promanage-service/src/test/java/com/promanage/service/impl/DocumentPermissionServiceTest.java`（新建）
   - 测试用例:
     - `shouldReturnDocument_whenDocumentExistsAndUserHasProjectAccess()`
     - `shouldThrowNotFoundException_whenDocumentNotFound()`
     - `shouldThrowForbiddenException_whenUserHasNoProjectAccess()`
   - 预期: 所有测试 FAIL（当前方法抛异常）

2. **GREEN** — 修复 `DocumentPermissionService.java`
   - 文件: `promanage-service/src/main/java/com/promanage/service/impl/DocumentPermissionService.java`
   - 方案: 注入 `DocumentMapper`（使用 `@Lazy` 避免循环依赖）
   - 实现: `getDocumentWithoutView(Long id)` → `documentMapper.selectById(id)`

3. **验证**: 运行测试 + `./mvnw compile -pl promanage-service`

---

## Phase 1: H1-H4 + M1 — API 合约路径/方法对齐（1.5 天）

**问题**: 4 个 Controller 路径/方法与 OpenAPI 合约不匹配

### H1: AuthController `/me` GET → POST

1. **RED** — `AuthControllerTest.java` 新增测试
   - `shouldGetCurrentUser_whenPostAuthMe()` — 验证 POST `/auth/me` 返回用户信息
2. **GREEN** — `AuthController.java:320` 改 `@GetMapping("/me")` → `@PostMapping("/me")`
3. 验证

### H2: AuthController `/refresh` 请求体

1. **RED** — 测试 `shouldRefreshToken_whenValidRefreshTokenJson()`
2. **GREEN** — `AuthController.java:254`
   - 新建 DTO: `RefreshTokenRequest` (record) 含 `refreshToken` 字段
   - 修改参数: `@RequestBody String` → `@RequestBody RefreshTokenRequest`
3. 验证

### H3: NotificationController 路径

1. **RED** — 测试 `shouldListNotifications_whenGetNotifications()`
2. **GREEN** — `NotificationController.java:77` 改 `@GetMapping("/list")` → `@GetMapping("")`
3. 验证

### H4: NotificationController mark-all-read

1. **RED** — 测试 `shouldMarkAllRead_whenPostNotificationsMarkAllRead()`
2. **GREEN** — `NotificationController.java:168` 改 `@PostMapping("/read-all")` → `@PostMapping("/mark-all-read")`
3. 验证

### M1: SearchController suggest → suggestions

1. **RED** — 测试 `shouldReturnSuggestions_whenGetSearchSuggestions()`
2. **GREEN** — `SearchController.java:109` 改 `@GetMapping("/suggest")` → `@GetMapping("/suggestions")`
3. 验证

---

## Phase 2: H9 — 成员角色更新接口（0.5 天）

**问题**: 缺少 `PUT /projects/{projectId}/members/{userId}` 端点

1. **RED** — `ProjectControllerTest.java` 新增
   - `shouldUpdateMemberRole_whenValidRequest()`
   - `shouldReturn404_whenMemberNotFound()`
   - `shouldReturn403_whenNoPermission()`
2. **GREEN**
   - `ProjectController.java` 新增 `updateMemberRole()` 方法
   - `IProjectService` 新增 `updateMemberRole(projectId, userId, role)` 接口方法
   - `ProjectServiceImpl` 实现（调用 `ProjectMemberMapper` 更新角色）
3. 验证

---

## Phase 3: M2-M3 — 搜索接口响应结构 + 多值过滤（1 天）

### M2: 搜索建议返回结构化对象

1. **RED** — `SearchControllerTest.java` 新增
   - `shouldReturnStructuredSuggestions_withTextTypeAndScore()`
   - `shouldFilterByTypes_whenTypesParamProvided()`
2. **GREEN**
   - 新建 DTO: `SearchSuggestionResponse` (record: text, type, score, context)
   - 修改 `SearchController` + `SearchServiceImpl` 返回 `List<SearchSuggestionResponse>`
3. 验证

### M3: 全局搜索多值过滤

1. **RED** — `SearchServiceImplTest.java` 新增
   - `shouldSearchMultipleTypes_whenCommaSeparatedTypes()`
   - `shouldSearchMultipleProjects_whenCommaSeparatedProjectIds()`
2. **GREEN** — `SearchServiceImpl` 解析逗号分隔参数
3. 验证

---

## Phase 4: M4-M5 — 文档收藏功能（1 天）

**问题**: `toggleFavorite` 空方法, `getFavoriteCount`/`isFavorited` 返回假值

1. **RED** — `DocumentServiceImplTest.java` 新增
   - `shouldToggleFavorite_whenCallingToggleFavorite()`
   - `shouldReturnTrue_whenDocumentIsFavorited()`
   - `shouldReturnFalse_whenDocumentNotFavorited()`
   - `shouldReturnCount_whenGetFavoriteCount()`
2. **GREEN** — `DocumentServiceImpl.java`
   - 注入 `DocumentFavoriteServiceImpl`
   - `toggleFavorite()` → 委托 `favoriteService.toggle(userId, docId)`
   - `isFavorited()` → `favoriteService.isFavorited(userId, docId)`
   - `getFavoriteCount()` → `favoriteService.getFavoriteCount(docId)`
3. 验证

---

## Phase 5: M6-M7 — 工时追踪按项目查询（1 天）

**问题**: `listTimeTracking(projectId)` 和 `getTotalHoursByProject()` 返回空/0

1. **RED** — `TaskTimeTrackingServiceImplTest.java` 新增
   - `shouldReturnTimeEntries_whenProjectHasTasks()`
   - `shouldReturnTotalHours_whenProjectHasTrackedTime()`
   - `shouldReturnEmpty_whenProjectHasNoTasks()`
2. **GREEN** — `TaskTimeTrackingServiceImpl.java`
   - 注入 `ITaskService` 或 `TaskMapper`
   - `listTimeTracking(projectId)` → 先查项目下所有任务 ID → 查工时记录
   - `getTotalHoursByProject(projectId)` → 同上路径 → 汇总
3. 验证

---

## Phase 6: M8-M9 — 变更影响分析 + 文档搜索标签过滤（1 天）

### M8: 变更影响分析

1. **RED** — `ChangeRequestServiceImplTest.java` 新增
   - `shouldReturnRealImpacts_whenAnalyzingChangeRequest()`
   - `shouldIncludeTaskImpacts_whenTasksLinkedToChangeRequest()`
2. **GREEN** — `ChangeRequestServiceImpl.java`
   - `performBasicImpactAnalysis()` → 查询关联的任务/文档/测试用例 → 构建真实 Impact 列表
3. 验证

### M9: 文档搜索标签过滤

1. **RED** — `DocumentSearchService` 测试
   - `shouldFilterByTags_whenTagsParamProvided()`
2. **GREEN** — `DocumentSearchService.java`
   - 解析 tags 参数 → JOIN document_tag 表过滤
3. 验证

---

## Phase 7: H5-H6 — 文档附件 + 文档关联端点（2 天）

### H5: 文档附件

1. **RED** — 新建 `DocumentAttachmentControllerTest.java`
   - `shouldListAttachments_whenDocumentExists()`
   - `shouldUploadAttachment_whenValidFile()`
2. **GREEN**
   - 新建实体 `DocumentAttachment` + Mapper
   - `DocumentController` 新增 `listAttachments()` / `uploadAttachment()` 端点
   - Service 层实现
3. 验证

### H6: 文档关联

1. **RED** — 新建 `DocumentRelationControllerTest.java`（或扩展现有测试）
   - `shouldListRelations_whenDocumentExists()`
   - `shouldCreateRelation_whenValidTargetDocument()`
2. **GREEN**
   - `DocumentController` 新增 `listRelations()` / `createRelation()` 端点
   - 复用已有 `DocumentRelationServiceImpl`
3. 验证

---

## Phase 8: H10-H12 — MinIO 文档上传下载（3-4 天）

**问题**: 上传/下载功能抛 "尚未实现" 异常

### 前置: MinIO 客户端配置

1. 确认 `application.yml` 中 MinIO 配置（已存在）
2. 新建 `MinioService` (infrastructure 层) — 封装上传/下载/删除/生成预签名 URL

### H10: 文档上传

1. **RED** — `DocumentServiceImplTest.java` 新增
   - `shouldUploadDocument_whenValidFile()`
   - `shouldCreateDocumentVersion_whenUploadSucceeds()`
   - `shouldThrowException_whenMinioUploadFails()`
2. **GREEN** — `DocumentServiceImpl.java`
   - 注入 `MinioService`
   - `upload()` → 校验文件 → 上传 MinIO → 创建/更新 Document 记录 → 创建版本记录
3. 集成测试（Testcontainers + MinIO）
4. 验证

### H11: 文档下载信息

1. **RED** — 测试
   - `shouldReturnDownloadInfo_whenDocumentExists()`
   - `shouldReturnPresignedUrl_forSecureDownload()`
2. **GREEN** — `DocumentServiceImpl.java`
   - `getDownloadInfo()` → 查文档 → 生成 MinIO 预签名 URL → 返回下载元数据
3. 验证

### H12: 文档下载

1. **RED** — 测试
   - `shouldDownloadDocument_whenFileExists()`
   - `shouldThrowException_whenDocumentNotFound()`
2. **GREEN** — `DocumentServiceImpl.java`
   - `downloadDocument()` → 查文档 → 从 MinIO 获取文件流 → 返回 Resource
3. 验证

---

## Phase 9: H7-H8 — 订阅管理 + 数据分析（4-5 天）

### H7: 订阅管理（4 端点）

1. **RED** — 新建 `SubscriptionControllerTest.java`
   - CRUD 测试覆盖
2. **GREEN**
   - 新建 `Subscription` 实体 + `SubscriptionMapper`
   - 新建 `ISubscriptionService` + `SubscriptionServiceImpl`
   - 新建 `SubscriptionController` (GET/POST/PUT/DELETE `/subscriptions`)
3. 验证

### H8: 数据分析（4 端点）

1. **RED** — 新建 `AnalyticsControllerTest.java`
   - `shouldReturnDashboardStats_whenCalled()`
   - `shouldReturnDocumentStats_whenCalled()`
   - `shouldReturnTaskStats_whenCalled()`
   - `shouldReturnTestCaseReusability_whenCalled()`
2. **GREEN**
   - 新建 `IAnalyticsService` + `AnalyticsServiceImpl`
   - 新建 `AnalyticsController`
   - 实现各统计聚合查询（复用已有 Mapper）
3. 验证

---

## Phase 10: L1 — 僵尸方法清理（0.25 天）

1. **RED** — 确认无调用方（grep 验证）
2. **GREEN** — 删除 `IDocumentService.getFolderTree()` + `DocumentServiceImpl.getFolderTree()`
3. 验证编译通过

---

## 验证方案

### 单元测试
- 每个修复项至少 2-3 个测试用例（正常路径 + 边界 + 异常）
- 命名: `shouldBehavior_whenScenario_expectedResult()`
- 使用 `@DisplayName` + AssertJ 断言

### 编译验证
- 每个 Phase 完成后: `./mvnw compile -pl promanage-service,promanage-api`

### 全量测试
- 每个阶段完成后: `./mvnw test`
- 最终: `./mvnw verify`

### 合约验证
- Phase 1/2/3 完成后，对比 `docs/from-promanage-contracts/openapi.yaml` 验证路径/方法/响应结构

---

## 关键文件清单

| 文件 | 修改类型 | Phase |
|------|---------|-------|
| `promanage-service/.../impl/DocumentPermissionService.java` | 修改 | 0 |
| `promanage-api/.../controller/AuthController.java` | 修改 | 1 |
| `promanage-api/.../controller/NotificationController.java` | 修改 | 1 |
| `promanage-api/.../controller/SearchController.java` | 修改 | 1,3 |
| `promanage-api/.../controller/ProjectController.java` | 修改 | 2 |
| `promanage-service/.../impl/SearchServiceImpl.java` | 修改 | 3 |
| `promanage-service/.../impl/DocumentServiceImpl.java` | 修改 | 4,8,10 |
| `promanage-service/.../impl/TaskTimeTrackingServiceImpl.java` | 修改 | 5 |
| `promanage-service/.../impl/ChangeRequestServiceImpl.java` | 修改 | 6 |
| `promanage-service/.../DocumentSearchService.java` | 修改 | 6 |
| `promanage-api/.../controller/DocumentController.java` | 修改 | 7 |
| 新建 MinIO Service | 新建 | 8 |
| 新建 Subscription 相关文件 | 新建 | 9 |
| 新建 Analytics 相关文件 | 新建 | 9 |

---

## 依赖说明

- Phase 0 无前置依赖，可立即开始
- Phase 1-6 相互独立，可并行开发
- Phase 7 依赖 Phase 0（权限服务修复后文档端点可用）
- Phase 8 依赖 MinIO 基础设施搭建
- Phase 9 独立，可随时开始
- Phase 10 最后执行（清理僵尸代码）

---

## 工期估算

| Phase | 内容 | 工期 | 优先级 |
|-------|------|------|--------|
| 0 | C1 权限服务修复 | 0.5 天 | P0 阻塞 |
| 1 | H1-H4+M1 API 合约对齐 | 1.5 天 | P1 |
| 2 | H9 成员角色更新 | 0.5 天 | P1 |
| 3 | M2-M3 搜索接口修复 | 1 天 | P2 |
| 4 | M4-M5 文档收藏 | 1 天 | P2 |
| 5 | M6-M7 工时追踪 | 1 天 | P2 |
| 6 | M8-M9 影响分析+标签过滤 | 1 天 | P2 |
| 7 | H5-H6 附件+关联 | 2 天 | P1 |
| 8 | H10-H12 MinIO 上传下载 | 3-4 天 | P1 |
| 9 | H7-H8 订阅+数据分析 | 4-5 天 | P1 |
| 10 | L1 僵尸方法清理 | 0.25 天 | P3 |
| **合计** | | **~15-17 天** | |

*2-3 名开发者并行可压缩至 8-10 个工作日*
