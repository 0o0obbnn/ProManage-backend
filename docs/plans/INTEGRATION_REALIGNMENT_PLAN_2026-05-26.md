# ProManage 后端 · 前后端集成对齐计划

> **日期**：2026-05-26
> **承接**：[`NEXT_DEVELOPMENT_PLAN_2026-05-15.md`](./NEXT_DEVELOPMENT_PLAN_2026-05-15.md)、[`NEXT_PRD_GAP_DEVELOPMENT_PLAN_2026-05-15.md`](./NEXT_PRD_GAP_DEVELOPMENT_PLAN_2026-05-15.md)
> **范围**：仅后端工作。前端对应方案见 [`promanage-frontend/docs/superpowers/plans/2026-05-26-integration-realignment-plan.md`](../../../promanage-frontend/docs/superpowers/plans/2026-05-26-integration-realignment-plan.md)
> **目标**：消除 `FrontendIntegrationCompatController` 的内存假数据，建立可验证的前后端契约。

---

## 1. 当前基线（用代码事实复核）

**分支**：`feature/phase9-10-subscription-analytics-minio-cleanup`

**代码规模（2026-05-26 实测）**：

| 维度 | 数量 | 备注 |
|------|------|------|
| Controller | 33 | `promanage-api/.../controller/*.java` |
| ServiceImpl | 37 | `promanage-service/.../impl/*.java` |
| Entity | 42 | `promanage-service/.../entity/*.java` |
| Flyway 迁移 | 25 | 最新 `V1.0.24__create_license_and_usage_snapshot_tables.sql` |
| Compat 控制器 | 2 | `AuthCompatController.java` (40 行)、`FrontendIntegrationCompatController.java` (938 行) |
| 后端测试 | ~58 | 含 PostgreSQLContainerBaseTest、CrossTenantAccess403Test、UnauthorizedAccess401Test、ContractTest 等 |

**最近 5 个 commit**：`868cf75 docs: update PRD gap closure evidence` → `341ffc1 fix(change): align impact analysis migration` → `92643e1 feat(documents): add preview and deep link APIs` → `07986e0 feat(notifications): add external delivery channels` → `a78a00f feat(documents): enforce folder shares in document permissions`

**结论**：后端业务深度 ≈ 75%-85%。`NEXT_DEVELOPMENT_PLAN_2026-05-15.md` 中规划的 workspace 硬化、folder share 闭环、notification delivery、document preview、deep links、change impact analysis 大部分已在 `e140c82`、`92643e1`、`07986e0`、`a78a00f` 等 commit 中落地。

---

## 2. 错位真相 · 证据链

### 2.1 双轨平行（这是关键，不是简单"前端用旧路径"）

| 域 | 后端真实控制器路径 | Compat 兜底路径 | 前端实际在调 |
|----|------------------|----------------|------------|
| Workspace | `WorkspaceController` @ `/api` → `/api/workspace/dashboard`、`pending-actions`、`recent-documents`、`activity-stream`、`my-change-requests`、`subscription-feed` (6 个，无 v1，单数) | `FrontendIntegrationCompatController` → `/api/v1/workspaces`、`/api/v1/workspaces/{id}`、`/api/v1/workspaces/personalized-cards` (v1，复数) | **Compat**（见 `promanage-frontend/src/api/modules/workspace.ts:7-34`） |
| Inbox | **无真实 InboxController** | Compat 提供 `/api/v1/inbox/items`、`{id}`、`read/claim/archive`、`approvals`、`approve/reject/reassign` (9 个) | **Compat 全部**（见 `inbox.ts:59-93`） |
| Dashboard | **无真实 DashboardController** | Compat 提供 `/api/v1/dashboard/{dev|pm|exec|qa|ext-vendor|ext-auditor|ext-customer}/*` (7 个) | **Compat 全部**（见 `dashboard.ts:10-53`） |
| Notification 主流 | `NotificationController` @ `/api/v1/notifications` → `POST /{id}/read`、`POST /mark-all-read`、`POST /batch` 等 | 无 | **方法不一致**：前端用 `PUT /{id}/read`、`PUT /read-all`、`POST /batch-delete`（见 `notification.ts:38-67`） |
| Notification rules/settings | **无真实端点** | Compat 提供 `/notifications/settings` GET/PUT、`/notifications/rules` CRUD | **Compat 全部**（见 `notification.ts:73-110`） |
| Admin (角色/权限/策略/审计日志) | `PermissionController` @ `/api/v1/permissions/*` 已有完整 CRUD | Compat 提供 `/admin/roles`、`/admin/policies`、`/admin/audit-logs/*`（10+ 端点） | **Compat**（前端 admin 路径与 PermissionController 不一致） |
| Feed | 后端 `SubscriptionController` 已有 `subscription-feed`（在 WorkspaceController 内） | Compat 提供 `/api/v1/feed` | **Compat**（前端 `feed.ts` 调 `/api/v1/feed`） |

### 2.2 内存假数据自白

`FrontendIntegrationCompatController.java:40-42`：

```java
private static final Map<Long, Set<String>> ROLE_PERMISSION_SELECTION = new ConcurrentHashMap<>();
private static final Map<String, Map<String, Object>> NOTIFICATION_RULES = new ConcurrentHashMap<>();
private static final AtomicLong NOTIFICATION_RULE_SEQ = new AtomicLong(1000);
```

— 该控制器 938 行全部用 `ConcurrentHashMap` 内存假数据驱动，dashboard / inbox / workspace / admin / notification 规则的前端 UI 在生产环境部署后会**重启即清零**。

### 2.3 双码协议（已被前端拦截器吃下）

后端 `Result.success()` 返回 `code = 200`（com.promanage.common.domain.Result），但前端 `request.ts:98` 的容忍逻辑是：

```typescript
if (code === 200 || code === 0) { return data }
```

说明历史上后端某次返回过 `code = 0`，前端做了"双码兼容"。这是债务，不是兼容设计。

### 2.4 AuthCompatController 已经无用

`AuthCompatController.java:34-39` 仅暴露 `POST /auth/register`（无 v1 前缀）。但前端 `src/api/modules/auth.ts:34` 已经在打 `/api/v1/auth/register` → 该控制器**事实上已无前端调用方**，可直接删除。

---

## 3. 目标

### 3.1 验收条件

- [ ] `FrontendIntegrationCompatController.java` 删除，或仅保留无前端调用方的过渡端点 ≤ 3 个，并标注 `@Deprecated` + 到期日期
- [ ] `AuthCompatController.java` 删除
- [ ] 前端 `request.ts` 中 `code === 0` 容忍代码可被安全移除（后端契约测试覆盖）
- [ ] 新增 `IntegrationContractTest`：扫前端 `src/api/modules/*.ts` 抽出全部 URL+method，对每条调 MockMvc 验证后端有对应端点（不验证业务逻辑，只验证 200 vs 404）
- [ ] WorkspaceController 路径与前端契约统一（详见 4.1）
- [ ] InboxController 和 DashboardController 落地为真实控制器
- [ ] Notification 主流端点 HTTP 方法与前端契约对齐

### 3.2 非目标

- 不重写已有业务逻辑
- 不变更数据库表（除非新增聚合视图）
- 不替换 Spring Boot 多模块结构

---

## 4. 实施计划（按域，可独立验证）

### Phase 1 · 测试与扫描基础设施（先行，0.5 周）

- [ ] **T1.1** 新建 `promanage-api/src/test/java/com/promanage/api/contract/FrontendApiContractTest.java`
  - 读取 `promanage-frontend/src/api/modules/*.ts`（脚本预生成 JSON 清单或 git submodule）
  - 对每条 `(method, url)` 调 MockMvc，断言响应不是 404
  - 输出差集报告 `target/frontend-backend-diff.md`
- [ ] **T1.2** 把 `FrontendApiContractTest` 加入 `mvn verify`，失败即阻断 CI
- [ ] **T1.3** 验证：在不改任何代码的前提下跑通该测试，输出当前**真实差集列表**（预计 50+ 条不匹配）

### Phase 2 · Workspace 域统一（1 周）

- [ ] **T2.1** 决策路径前缀：保留前端的 `/api/v1/workspaces`（复数 + v1），废弃后端单数旧路径
- [ ] **T2.2** 将 `WorkspaceController.java` 的 6 个端点：
  - `/api/workspace/dashboard` → `/api/v1/workspaces/dashboard`
  - `/api/workspace/pending-actions` → `/api/v1/workspaces/pending-actions`
  - `/api/workspace/recent-documents` → `/api/v1/workspaces/recent-documents`
  - `/api/workspace/activity-stream` → `/api/v1/workspaces/activity-stream`
  - `/api/workspace/my-change-requests` → `/api/v1/workspaces/my-change-requests`
  - `/api/workspace/subscription-feed` → `/api/v1/workspaces/subscription-feed`
- [ ] **T2.3** 将 Compat 中的 `/api/v1/workspaces`、`/api/v1/workspaces/{id}` 改为真实实现：聚合 Organization + ProjectMember，输出真用户可访问的工作空间清单
- [ ] **T2.4** 将 Compat 中的 `/api/v1/workspaces/personalized-cards`（GET/POST）落到 `User.preferences` 字段（新增 jsonb 列，迁移 `V1.0.25__add_user_preferences.sql`）
- [ ] **T2.5** 删除 `FrontendIntegrationCompatController` 中 workspace 相关 5 个方法
- [ ] **T2.6** `WorkspaceControllerTest.java` 扩展：旧路径返回 404，新路径返回真实数据
- [ ] **T2.7** 跑 `FrontendApiContractTest`，确认 workspace 域 0 差集

### Phase 3 · Inbox 域真实化（1.5 周）

- [ ] **T3.1** 设计 Inbox 聚合层：`InboxItem` 不是新实体，是 `Notification`+`ChangeRequestApproval`+`Task assigned-to-me` 的视图聚合
- [ ] **T3.2** 新建：
  - `promanage-service/.../service/IInboxService.java`
  - `promanage-service/.../impl/InboxServiceImpl.java`
  - `promanage-api/.../controller/InboxController.java` @ `/api/v1/inbox`
- [ ] **T3.3** 实现 9 个端点（按前端 `inbox.ts:59-93` 契约）：
  - `GET /items`、`GET /items/{id}`
  - `POST /items/read`、`/claim`、`/archive`
  - `GET /approvals`
  - `POST /approvals/{id}/approve`、`/reject`、`/reassign`
- [ ] **T3.4** 审批动作复用 `ChangeRequestServiceImpl` 已有审批方法，不重写
- [ ] **T3.5** 新增 `InboxControllerTest` + `InboxServiceImplTest`
- [ ] **T3.6** 删除 Compat 中 inbox 相关 9 个方法

### Phase 4 · Dashboard 域真实化（1.5 周）

- [ ] **T4.1** 设计：dashboard 数据是只读聚合，按角色不同口径返回。新建 `IDashboardService` + `DashboardServiceImpl`，复用现有 Service
- [ ] **T4.2** 新建 `DashboardController` @ `/api/v1/dashboard`，实现 7 个角色端点：
  - `/dev/task-flow` ← 聚合 `TaskServiceImpl.findByAssignee` + 缺陷统计（暂用 ChangeRequest 状态映射）
  - `/pm/feedback-aggregate` ← 聚合 `UserEventServiceImpl`（负向反馈）+ 文档草稿
  - `/exec/portfolio` ← 聚合 ProjectActivity + ChangeRequest 风险等级
  - `/qa/lab` ← 聚合 TestCase + TestExecution
  - `/ext-vendor/scope` ← P2 推迟（标 501 Not Implemented，前端兜底显示）
  - `/ext-auditor/timeline` ← 聚合 AuditLog
  - `/ext-customer/health` ← P2 推迟
- [ ] **T4.3** 删除 Compat 中 dashboard 相关 7 个方法（保留 P2 标 `@Deprecated`）
- [ ] **T4.4** `DashboardControllerTest` 覆盖 5 个真实端点（含权限拒绝场景）

### Phase 5 · Notification 域契约对齐（1 周）

- [ ] **T5.1** 决策 HTTP 方法：保留后端现状（`POST /{id}/read`、`POST /mark-all-read`），由前端调整。后端不变。
- [ ] **T5.2** 但**新增真实端点**（前端独有需要）：
  - `GET /api/v1/notifications/{id}` — 通知详情（当前后端无此端点）
  - `DELETE /api/v1/notifications/clear-read` — 清空已读
  - `POST /api/v1/notifications/batch-delete` — 别名 `POST /batch`，接收 `{ids: number[]}`
- [ ] **T5.3** 把 NotificationRule + NotificationSettings 从 Compat 迁到真实控制器：
  - `NotificationRuleController` 已存在（`promanage-api/.../controller/NotificationRuleController.java`），核对其路径是否与前端 `/api/v1/notifications/rules` 一致
  - 若不一致，统一到前端契约
  - Notification settings 落到 `UserNotificationPreference` 实体（已有 `add_notification_digest_preferences.sql`），扩展 Service 即可
- [ ] **T5.4** 删除 Compat 中 notification 相关 8 个方法
- [ ] **T5.5** `NotificationControllerTest` + `NotificationRuleControllerTest` 补充契约场景

### Phase 6 · Admin 域对齐（0.5 周）

- [ ] **T6.1** 前端 `/admin/roles`、`/admin/roles/{id}/permissions`、`/admin/policies`、`/admin/audit-logs/*` 映射到现有 `PermissionController` 与 `AuditLogServiceImpl`
- [ ] **T6.2** 决策：在 PermissionController 加别名端点（OPTION A），或推动前端改路径（OPTION B）。建议 A — 后端加 6 个 `@GetMapping` 别名，转发到既有方法
- [ ] **T6.3** 新建 `PolicyController` 包装 `PermissionServiceImpl.listPolicies`（如不存在则按 PRD 落地最小实现）
- [ ] **T6.4** 删除 Compat 中 admin 相关 6 个方法

### Phase 7 · 清理与契约门 (0.5 周)

- [ ] **T7.1** 删除 `AuthCompatController.java`
- [ ] **T7.2** 删除 `FrontendIntegrationCompatController.java`（确认所有 50+ 端点已迁移或显式标记为 P2 推迟）
- [ ] **T7.3** 统一 `Result.success()` 返回 `code = 200`，移除任何 `code = 0` 历史路径；与前端协调同步移除其拦截器兼容
- [ ] **T7.4** `FrontendApiContractTest` 在 CI 中升级为 **强约束**：差集非空 → 红
- [ ] **T7.5** 文档：更新 `docs/04-api/openapi.yaml` 反映新端点；更新 `README.md` API 端点列表

---

## 5. 风险与降级

| 风险 | 影响 | 应对 |
|------|------|------|
| Phase 4 dashboard 聚合查询性能差 | dashboard 首屏慢 | 加 Caffeine 缓存（`@Cacheable("dashboard")`），TTL 60s |
| Phase 3 Inbox 聚合跨 3 个领域 | 数据一致性问题 | 一次性 query + Stream merge，不引入事务跨域 |
| 前端 stores 大量假数据驱动的 UI 在真实数据下崩 | 联调期回归暴增 | 每 Phase 完成后约前端跑对应模块 E2E |
| 删除 Compat 时漏迁移 | 前端 404 | T1.1 的契约测试是安全网 |

---

## 6. 与现有 NEXT_DEVELOPMENT_PLAN_2026-05-15.md 的关系

| 该计划任务 | 本计划如何承接 |
|----------|-------------|
| § Workspace and Subscription Hardening | Phase 2 直接承接，但加上"路径对齐"维度 |
| § Folder Sharing Permission Closure | 已在 `a78a00f` 完成，本计划不重复 |
| § Notification Delivery | 已在 `07986e0` 完成，本计划仅做路径/方法对齐（Phase 5）|
| § Document Preview and Deep Links | 已在 `92643e1` 完成，本计划不重复 |
| § Change Impact Analysis | 已在 `341ffc1`、`92a9c36` 完成 |
| § Test Stabilization (Mockito) | 仍 OPEN — 不在本计划范围，请先单独修复，否则 Phase 1 契约测试无法跑 |

**Mockito 测试阻塞是前置依赖**：若 `mvn test` 因 Mockito self-attach 失败，Phase 1 的 `FrontendApiContractTest` 跑不起来。建议本计划 Day 1 先解 Mockito。

---

## 7. 估算与里程碑

| Phase | 工作量 | 关键产出 |
|-------|--------|---------|
| 1 测试基建 | 0.5 周 | 契约测试跑通，差集报告 |
| 2 Workspace | 1 周 | 6 端点路径统一 + Compat workspace 5 方法删除 |
| 3 Inbox | 1.5 周 | InboxController 落地 + Compat inbox 9 方法删除 |
| 4 Dashboard | 1.5 周 | DashboardController 落地 + Compat dashboard 7 方法删除 |
| 5 Notification | 1 周 | 方法/路径对齐 + Compat notification 8 方法删除 |
| 6 Admin | 0.5 周 | 路径别名 + Compat admin 6 方法删除 |
| 7 清理 | 0.5 周 | 两个 Compat 类删除 + 契约门 CI 化 |
| **合计** | **6.5 周** | **Compat 控制器 0 类** |

---

## 8. 验收信号

- `find promanage-api/src/main -name "*Compat*.java"` 返回 0 结果
- `mvn verify` 含 `FrontendApiContractTest` 通过
- 前端 `request.ts` 中 `code === 0` 容忍代码被移除（PR 联动）
- 前端 dashboard / inbox / workspace 页面在 H2 空库下显示"暂无数据"而非内存假数据（行为可观察）
- OpenAPI 文档反映 90%+ 真实端点

---

## 9. 后续动作

- 完成本计划后，将 OpenSpec 流程切入剩余工作（特别是 Phase 11-12，参见 `docs/07-codex/Phase11-12规划.md`）
- 每个 Phase 完成时，与前端的 [`2026-05-26-integration-realignment-plan.md`](../../../promanage-frontend/docs/superpowers/plans/2026-05-26-integration-realignment-plan.md) 对应阶段同步关闭
