---
kind: 工作
status: 进行中
updated: 2026-06-04
kanban_order: 1
---

# ProManage 后端 · 集成对齐计划修复方案

> **日期**：2026-05-28
> **承接**：[`INTEGRATION_REALIGNMENT_PLAN_2026-05-26.md`](./INTEGRATION_REALIGNMENT_PLAN_2026-05-26.md)
> **范围**：基于 2026-05-28 复核审查，针对计划标 `[x]` 完成但实质未达成的项进行修复
> **核心目标**：把"门面式完成"补成"实质性完成"，消除残留的内存假数据与桩数据，让验收信号真实可验证

---

## 0. 复核结论与修复范围

### 0.1 计划已真实完成的项（不在本修复方案范围）

- ✅ `FrontendIntegrationCompatController.java`、`AuthCompatController.java` 已删除（`find` 返回 0）
- ✅ `ResultCode.SUCCESS` = 200
- ✅ `FrontendApiContractTest` 通过，173 前端端点 0 差集
- ✅ `V1.0.25__add_user_preferences.sql` 已落地，`tb_user.preferences JSONB`
- ✅ `InboxController` / `DashboardController` / `AdminController` / `WorkspaceLegacyAliasController` 路径与前端契约对齐
- ✅ `InboxServiceImpl` 真实聚合 Task + Notification + ChangeRequest，写操作落到 mapper
- ✅ `NotificationRuleController` 落到 `INotificationRuleService` 真实持久化
- ✅ `WorkspaceController` 个性化卡片排序写入 `tb_user.preferences`

### 0.2 本修复方案要解决的问题（实证清单）

> **2026-05-29 复核更新**：用 5 个 Claude Code 自动化项（含 `fail-loud-reviewer` 子代理）落地时实测发现，F-001、F-005 在写本方案之前**已被另一个分支或会话实施完成**，2026-05-26 审查时看到的代码状态是过期的。F-003 反例分布远大于初始估计。下表已据此更新。

| ID | 级别 | 位置 | 问题摘要 | 状态 |
|----|------|------|----------|------|
| F-001 | 🔴 P0 | `PolicyController.java`（旧 :40-71） | ~~`ConcurrentHashMap` + 静态预置 3 条假策略~~ → 已改造为注入 `ISecurityPolicyService`，`V1.0.26__create_security_policy_table.sql` 与 `SecurityPolicy` 实体/Mapper/ServiceImpl 全部就位 | ✅ **已完成（复核时状态过期）** |
| F-002 | 🔴 P0 | CI / 测试基础设施 | `mvn test` 107/240 测试被 `assumeTrue(System.getProperty("run.integration.tests"))` 跳过；实测 `pom.xml` **尚无 `-P integration` profile**，目前只能用 `-Drun.integration.tests=true` 触发 | ⏳ 待修复 |
| F-003 | 🟠 P1 | `NotificationController.java`(13 处 catch + 9 处 orElse) / `NotificationRuleController.java`(7) / `SubscriptionController.java`(3) / `ProjectServiceImpl.java`(2) | catch-all 把异常吞成 `Result.success(empty)` 或 `orElse(null)` 把空登录态推到 Service；**实测分布远大于初版估计的 3 处** | ⏳ 待修复（工作量上调） |
| F-004 | 🟠 P1 | `DashboardServiceImpl.java:101-107`（`getDevTaskFlow`） | `buildPipeline` 三阶段硬编码，`agentConsole.activeAgents` 是 `myTasks.size()/5+1` 编造值 | ⏳ 待修复 |
| F-005 | 🟡 P2 | `AdminController.java`（旧 :112-113） | ~~`getAuditLogDetail` 硬塞 `beforeJson: {}` + `afterJson: {}`~~ → `V1.0.27__add_audit_log_payload_columns.sql` 已添加 `before_payload`/`after_payload` JSONB 字段；仍需校验 `AdminController` 是否已读这两个字段（见 §3.1 修订） | 🟡 **数据层已完成，Controller 读取层待验证** |
| F-006 | 🟡 P2 | `WorkspaceLegacyAliasController.java:25-55` | 直接返回 HTTP 410，未按 §4.1 T2.2 实现"转发到 v1"。如果前端已切，则该 Controller 是死代码 | ⏳ 待决策 |
| F-007 | 🟡 P2 | `InboxServiceImpl.java:51-72` | `listInboxItems` 单次加载 600 条到内存再过滤分页 | ⏳ 待修复 |
| F-008 | 🟡 P2 | 计划 §3.1 vs §8 | T7.5 一处 `[x]` 一处 `[ ]`；§8 `mvn test` 漏报 Skipped；Controller 数量 33→34 实际 35 | ⏳ 待修复 |
| F-009 | 🟢 P3 | `NotificationController.java:169-172, 215-218` | PUT 别名 `/{id}/read`、`/read-all` 是死代码（前端实际用 POST） | ⏳ 待修复 |
| F-010 | 🟢 P3 | `PolicyController.java:74` 等 | `hasAnyAuthority('ORGANIZATION_VIEW','org:view')` 大小写 + 命名空间两套权限混用 | ⏳ 待修复 |

---

## 1. P0 修复（必须，阻塞验收）

### 1.1 F-001 · PolicyController 落到数据库 ✅ **已完成（2026-05-29 复核确认）**

**完成证据**（2026-05-29 实测）：

```bash
$ grep -nE "ConcurrentHashMap|securityPolicyService|ISecurityPolicy" \
    promanage-api/src/main/java/com/promanage/api/controller/PolicyController.java
8:import com.promanage.service.service.ISecurityPolicyService;
29:    private final ISecurityPolicyService securityPolicyService;
41:    List<SecurityPolicy> list = securityPolicyService.listPolicies();
58:    SecurityPolicy created = securityPolicyService.createPolicy(policy);
73:    SecurityPolicy updated = securityPolicyService.updatePolicy(policy);
82:    securityPolicyService.updateStatus(id, request.getEnabled());
# ConcurrentHashMap 在该文件 0 命中
```

**已就位的产物**：

- ✅ `promanage-service/src/main/resources/db/migration/V1.0.26__create_security_policy_table.sql`（1.1K）
- ✅ `promanage-service/src/main/java/com/promanage/service/entity/SecurityPolicy.java`
- ✅ `promanage-service/src/main/java/com/promanage/service/mapper/SecurityPolicyMapper.java`
- ✅ `promanage-service/src/main/java/com/promanage/service/impl/SecurityPolicyServiceImpl.java`
- ✅ `PolicyController` 已注入 `ISecurityPolicyService`，所有 CRUD 走数据库

**为何审查时看到旧版本**：复核 2026-05-26 时，git 工作区显示的是某历史 commit 的 `PolicyController.java`，而磁盘上其他改动（迁移 + Service）已落地但 Controller 未提交。

**剩余动作**（独立小任务，建议合并到 F-010 一起做）：

- [ ] 新增 `PolicyControllerTest` 覆盖 list / create / update / status toggle 4 用例（如尚未存在）
- [ ] 删除 `@Tag` 描述中残留的"内存态兼容端点"措辞（如仍存在）
- [ ] 永久防回归：本方案已配套交付 `.claude/settings.json` 中的 `PostToolUse` hook，编辑 Controller 时若出现 `ConcurrentHashMap + ID_GEN` 组合直接 `exit 2` 阻断

**实际投入**：0 人天（已完成）；剩余测试覆盖估算 0.2 人天。

---

### 1.2 F-002 · 集成测试在 `mvn test` 中真跑

**问题证据**：

```
[WARNING] Tests run: 240, Failures: 0, Errors: 0, Skipped: 107
```

跳过的 107 个含 `CrossTenantAccess403Test`（8）、`UnauthorizedAccess401Test`（17）、`RoleBasedPermissionTest`（14）、`SubscriptionExpiryIntegrationTest`（12）等核心安全测试。每个测试用 `Assumptions.assumeTrue(System.getProperty("run.integration.tests") != null)` 跳过。

**修复方案（二选一）**：

| 方案 | 描述 | 优劣 |
|------|------|------|
| A. CI 增加 profile | `mvn verify` 默认带 `-Drun.integration.tests=true`，本地 `mvn test` 仍可跳过 | 最小改动，但默认 `mvn test` 仍误导 |
| B. 默认开启 + Docker 守卫 | 默认跑集成测试，仅当 Docker 不可用时跳过（用 `DockerClientFactory.instance().isDockerAvailable()`） | 行为更诚实，但本地无 Docker 用户会失败 |

**推荐：方案 A + 方案 B 的混合** — 拆出独立的 surefire 配置：
1. `mvn test`：默认跑单元测试（不带 `-Drun.integration.tests`，集成测试 `assumeTrue` 跳过，但报告显式标记为 "DISABLED (integration tier)"）
2. `mvn verify` 或 `mvn -P integration test`：触发 `-Drun.integration.tests=true`，强制跑全量
3. CI（GitHub Actions / GitLab CI）配置 `mvn verify -P integration` 作为 PR 阻断门

**实施步骤**：

1. **修改 `promanage-api/pom.xml`**，添加 `integration` profile：
   ```xml
   <profiles>
     <profile>
       <id>integration</id>
       <build>
         <plugins>
           <plugin>
             <artifactId>maven-surefire-plugin</artifactId>
             <configuration>
               <systemPropertyVariables>
                 <run.integration.tests>true</run.integration.tests>
               </systemPropertyVariables>
             </configuration>
           </plugin>
         </plugins>
       </build>
     </profile>
   </profiles>
   ```

2. **新增 CI 配置**（如 `.github/workflows/pr.yml`）：
   ```yaml
   - run: mvn -B -P integration verify
   ```

3. **修改 `INTEGRATION_REALIGNMENT_PLAN_2026-05-26.md` §8** 验收信号：
   ```
   - [x] `mvn -P integration verify` 通过：Tests run: 240, Failures: 0, Errors: 0, Skipped: 0
   - [x] `mvn test` (单元层) 通过：Tests run: 133, Failures: 0, Errors: 0, Skipped: 107 (集成测试需 -P integration)
   ```

**验收标准**：

- [ ] `mvn -P integration test` 输出 `Skipped: 0`（或仅 Docker 不可用时的合理跳过）
- [ ] `mvn -P integration verify` BUILD SUCCESS
- [ ] CI workflow 文件存在并把 `-P integration verify` 作为 PR 必过门
- [ ] 计划 §8 验收信号修正为真实状态

**估算工时**：0.5 人天

---

## 2. P1 修复（高优先级，影响功能正确性）

### 2.1 F-003 · 全域 fail-loud 反例清理（含 NotificationController 等 4 个文件）

> **2026-05-29 范围与工作量上调**：原计划只针对 NotificationController 3 处 `catch+Result.success`。`fail-loud-reviewer` 子代理实测发现反例分布远更广：

| 文件 | `catch (Exception)` | `SecurityUtils...orElse(null)` | 备注 |
|------|---------------------|--------------------------------|------|
| `NotificationController.java` | **13** | **9** | 行 81/135/149/174/188/202/217/231/278/293/306/320/359 |
| `NotificationRuleController.java` | 3（catch+error） | 4 | 应改 `orElseThrow` |
| `SubscriptionController.java` | — | 3 | 应改 `orElseThrow` |
| `ProjectServiceImpl.java` | — | 2 | 应改 `orElseThrow` |
| **合计** | **16** | **18** | 共 **34 处**需修改 |

**问题证据（典型示例）**：

```java
// NotificationController.java:88-106 — 类型 A：catch+success
@GetMapping("")
public Result<Page<NotificationResponse>> getUserNotifications(...) {
    try { ... }
    catch (Exception e) {
        log.warn("获取通知列表失败，联调降级返回空列表: {}", e.getMessage());
        Page<NotificationResponse> empty = new Page<>(page, size, 0);
        empty.setRecords(List.of());
        return Result.success(empty);  // ← 异常→200 OK + []
    }
}

// NotificationController.java:113 — 类型 B：orElse(null)
Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
// → 将"未登录"模糊化为"匿名用户 ID 为 null"，问题被推到 service 层
```

**修复方案**：

1. **类型 A（catch+Result.success）**：删除外层 `try/catch (Exception)`，让异常抛到 `GlobalExceptionHandler`
2. **类型 B（orElse(null)）**：改 `orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"))`
3. 保留对**明确业务异常**的转换（如 `NotFoundException` → 404），不要 catch `Exception`
4. **合理降级例外**（不在修改范围）：
   - `dispatchDigestNow` / `getPendingDigestCount` 等异步触发端点
   - ElasticsearchSearchBackend → DatabaseSearchBackend fallback
   - MinIO 不可用回退占位 URL
   - 详见 `.claude/agents/fail-loud-reviewer.md` 第 3 节误报清单

**改后示例**：

```java
@GetMapping("")
public Result<Page<NotificationResponse>> getUserNotifications(
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int size) {
    Long userId = SecurityUtils.getCurrentUserId()
            .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    Page<Notification> notifications = notificationService.getUserNotifications(userId, page, size);
    Page<NotificationResponse> result = new Page<>(notifications.getCurrent(), notifications.getSize(), notifications.getTotal());
    result.setRecords(notificationDtoMapper.toDtoList(notifications.getRecords()));
    return Result.success(result);
}
```

**实施步骤**：

| 步骤 | 动作 |
|------|------|
| 1 | 调 `fail-loud-reviewer` 子代理全扫，产出 CRITICAL/HIGH 清单（含每处 `old_string`/`new_string`） |
| 2 | 逐文件 Edit：NotificationController → NotificationRuleController → SubscriptionController → ProjectServiceImpl |
| 3 | 每个文件改完后跑该文件对应的 `*Test.java`，补"未登录返 401"用例 |
| 4 | 跑 `mvn -Drun.integration.tests=true verify`（含 `UnauthorizedAccess401Test` 17 个用例） |
| 5 | 跑 `FrontendApiContractTest` 确认 0 差集 |
| 6 | 复扫一次 `fail-loud-reviewer`，CRITICAL/HIGH 必须 0 命中 |

**验收标准**：

- [ ] `grep -nE "catch \(Exception" promanage-api/src/main/java/com/promanage/api/controller/NotificationController.java` ≤ 2 行（仅保留 `dispatchDigestNow`、`getPendingDigestCount` 异步路径）
- [ ] `grep -rEn "SecurityUtils\.getCurrentUserId\(\)\.orElse\(null\)" promanage-api/src/main promanage-service/src/main` 返回 **0 行**
- [ ] 未登录调 `GET /api/v1/notifications` 返回 **401**（不是 200 OK + []）
- [ ] `NotificationControllerTest` + `NotificationRuleControllerTest` + `SubscriptionControllerTest` + `ProjectServiceImplTest` 各新增至少 1 个"未登录/权限不足"用例
- [ ] `mvn -Drun.integration.tests=true verify` BUILD SUCCESS
- [ ] `fail-loud-reviewer` 复扫 CRITICAL/HIGH 0 命中

**估算工时**：~~0.5 人天~~ → **1.5 人天**（34 处修改 + 4 个文件配套测试补强）

---

### 2.2 F-004 · DashboardServiceImpl 桩数据替换或显式标记

**问题证据**：

```java
// DashboardServiceImpl.java:100-107
List<Map<String, Object>> buildPipeline = new ArrayList<>();
buildPipeline.add(pipelineStage("build", "success", 60000));
buildPipeline.add(pipelineStage("test", mergedCr > 0 ? "success" : "running", 90000));
buildPipeline.add(pipelineStage("deploy", totalCr > 0 ? "pending" : "success", totalCr > 0 ? null : 45000));

Map<String, Object> agentConsole = new LinkedHashMap<>();
agentConsole.put("activeAgents", Math.max(1, Math.min(5, myTasks.size() / 5 + 1)));
agentConsole.put("suggestionsPending", (int) Math.min(99, totalCr));
```

`buildPipeline` 阶段、`activeAgents` 数都是编造值，不是真实 CI/CD 状态。

**修复方案**：

**短期（本计划范围内）**：

1. 删除 `buildPipeline` 与 `agentConsole` 的编造值生成代码
2. 返回 `buildPipeline: []`、`agentConsole: { activeAgents: 0, suggestionsPending: 0 }`，并在响应顶层加 `meta.partial: true`、`meta.partialFields: ["buildPipeline", "agentConsole"]` 字段，前端据此显示"暂未接入"占位
3. 在 Controller `@Operation` 的 description 中标注"buildPipeline / agentConsole 字段为待接入占位，详见 Phase-12 计划"

**长期（不在本修复范围，登记到 backlog）**：

- buildPipeline：接入真实 CI 数据（如 GitHub Actions / Jenkins / GitLab Pipeline API），建议新建 `PipelineSnapshotService`
- agentConsole：接入 AI Agent 服务后填充真实数据

**实施步骤**：

| 步骤 | 动作 |
|------|------|
| 1 | 把 `buildPipeline` 生成逻辑替换为 `List.of()` |
| 2 | `agentConsole` 字段值清零并标 partial |
| 3 | `IDashboardService.getDevTaskFlow` 返回的 Map 加 `meta` 子结构 |
| 4 | 跑 `DashboardControllerTest`，若旧用例断言这些字段值则改断言为 `partial: true` |
| 5 | `docs/plans/BACKLOG_DASHBOARD_INTEGRATION.md` 登记长期任务 |

**验收标准**：

- [ ] `grep -nE 'pipelineStage\("build"|activeAgents.*myTasks\.size' promanage-service/src/main/java/com/promanage/service/impl/DashboardServiceImpl.java` 返回 0 行
- [ ] 调 `GET /api/v1/dashboard/dev/task-flow` 响应中 `meta.partial == true`，`buildPipeline == []`
- [ ] backlog 文档存在
- [ ] `DashboardControllerTest` 至少含 1 个断言 `meta.partial` 的用例

**估算工时**：0.5 人天

---

## 3. P2 修复（中优先级，质量与一致性）

### 3.1 F-005 · AdminController 审计日志详情返回真实 payload

**修复方案**：

**数据层（已完成，2026-05-29 复核确认）**：

- ✅ `V1.0.27__add_audit_log_payload_columns.sql` 已落地（1.3K）
- ✅ `tb_audit_log` 已添加 `before_payload JSONB` + `after_payload JSONB` 字段
- ✅ Comment 注释完整：`'变更前负载数据(JSON格式)'` / `'变更后负载数据(JSON格式)'`

**Controller / Service 层（待验证）**：

1. 核查 `AuditLog` 实体是否已补 `beforePayload` / `afterPayload` 字段
2. 核查 `AdminController.getAuditLogDetail`（`AdminController.java:103-115`）是否仍 hard-code `Map.of()`，还是已读真实字段
3. 核查 `AuditLogService`（如存在）写入侧是否填充新字段
4. 若 Controller 仍 hard-code `Map.of()`：改为从实体取，没有则返回 `null` 而不是空 Map

**实施步骤**：

| 步骤 | 动作 |
|------|------|
| 1 | `grep -n "beforePayload\|afterPayload\|before_payload" promanage-service/src/main/java/com/promanage/service/entity/AuditLog.java` 看实体是否已补字段 |
| 2 | `grep -n "beforeJson\|afterJson" promanage-api/src/main/java/com/promanage/api/controller/AdminController.java` 看 Controller 是否已读真实字段 |
| 3 | 根据 1+2 结果决定剩余工作：若实体未补则补；若 Controller 仍 `Map.of()` 则改读 |
| 4 | 新增/补 `AdminControllerTest.getAuditLogDetail_withPayload_returnsRealJson` 用例 |

**验收标准**：

- [ ] `grep -n "before_payload\|after_payload" promanage-service/src/main/resources/db/migration/V1.0.27*.sql` 返回 ≥ 2 行 ✅（已确认）
- [ ] `AuditLog` 实体含 `beforePayload` 与 `afterPayload` 字段（`@TableField` 映射 `before_payload` / `after_payload`）
- [ ] `grep "Map\.of\(\)" promanage-api/src/main/java/com/promanage/api/controller/AdminController.java` 不再用于 audit detail 占位
- [ ] 调 `GET /api/v1/admin/audit-logs/{id}` 对无 payload 的旧日志返回 `beforePayload: null, afterPayload: null`；对新日志返回真实 JSON
- [ ] `AdminControllerTest` 新增 ≥ 1 用例覆盖真实 payload 读取

**估算工时**：~~0.5 人天~~ → **0.2 人天**（数据层已完成，仅 Controller / 实体校验）

---

### 3.2 F-006 · WorkspaceLegacyAliasController 行为澄清

**决策**：调研前端 `git log -- src/api/modules/workspace.ts` 与生产分支当前调用方，二选一：

| 选项 | 行为 | 适用情况 |
|------|------|---------|
| A. 真转发到 v1 | `dashboardAlias()` 内部调 `WorkspaceController.dashboard()` 并返 200 + 真数据 | 前端旧版本仍在生产 |
| B. 直接删除 | 删除 `WorkspaceLegacyAliasController.java` | 前端已全切到 v1（FrontendApiContractTest 已 0 差集证明） |

**推荐 B**：契约测试已证 0 差集 → 旧路径无前端调用方 → 该 Controller 是死代码。

**验收标准**：

- [ ] 若选 B：`find ... WorkspaceLegacyAliasController.java` 返回 0；`FrontendApiContractTest` 仍 0 差集；Controller 数量从 35 减至 34
- [ ] 若选 A：访问 `/api/workspace/dashboard` 返 200 且数据与 `/api/v1/workspaces/dashboard` 一致；新增 `WorkspaceLegacyAliasControllerTest` 覆盖

**估算工时**：0.3 人天

---

### 3.3 F-007 · InboxServiceImpl 分页下沉到 SQL

**问题**：`listInboxItems` 单次加载 600 条到内存再分页。

**修复方案（保守）**：

1. 把"先全量加载再过滤分页"改为分别查 3 个数据源，按 type 参数路由：
   - `type == "TASK"` → 只查 Task，SQL 层分页
   - `type == "NOTIFICATION"` → 只查 Notification，SQL 层分页
   - `type == "APPROVAL"` → 只查 ChangeRequest，SQL 层分页
   - `type == null` → 按时间倒序合并；每个源仅取 `pageSize` 条而非 200 条（仍内存合并，但量小可接受）
2. 在 Controller 上加 `@Cacheable("inbox-list")` TTL 30s（防止前端频繁刷新）

**验收标准**：

- [ ] 在 5k+ 通知库下 `GET /api/v1/inbox/items?type=NOTIFICATION&pageSize=20` p95 < 200ms（jmeter 或 wrk 验证）
- [ ] `MAX_SCAN_SIZE = 200` 常量被删除或不再用于全量扫描
- [ ] `InboxControllerTest` 新增 `listInboxItems_withTypeFilter_paginatesAtSqlLayer` 用例

**估算工时**：1.0 人天

---

### 3.4 F-008 · 计划文档自洽性修正

**修复方案**：直接编辑 `INTEGRATION_REALIGNMENT_PLAN_2026-05-26.md`：

| 位置 | 当前 | 改为 |
|------|------|------|
| §3.1 验收条件最后一项 | `[x] T7.5 OpenAPI 文档反映 90%+` | `[ ] OpenAPI 文档反映 90%+（持续维护项）` |
| §8 第 3 行 | `mvn test 240 tests, 0 failures, 0 errors ✅` | `mvn test 单元层 133 通过 / 107 集成测试需 -P integration ✅` |
| §8 第 5 行 | `Controller 数量从 33 增至 34` | `Controller 数量从 33 增至 35（删 2 Compat、新增 5：Inbox/Dashboard/Admin/Policy/WorkspaceLegacyAlias）` |

**验收标准**：

- [ ] `grep "Tests run: 240" docs/plans/INTEGRATION_REALIGNMENT_PLAN_2026-05-26.md` 返回 0（已删除误导陈述）
- [ ] §3.1 与 §8 关于 T7.5 不再矛盾

**估算工时**：0.1 人天

---

## 4. P3 修复（低优先级，可与其它任务一起做）

### 4.1 F-009 · NotificationController 删除未使用的 PUT 别名

**理由**：前端 `notification.ts:39, 46` 实际全用 POST，行 169-172 与 215-218 的 PUT 别名是死代码。

**实施**：删除 `markAsReadAlias` 与 `markAllAsReadAlias` 两个方法。

**验收标准**：

- [ ] `grep -n "@PutMapping" promanage-api/src/main/java/com/promanage/api/controller/NotificationController.java` 返回行数减 2（仅保留 `/settings` 一个 PUT）
- [ ] `FrontendApiContractTest` 0 差集

**估算工时**：0.1 人天

---

### 4.2 F-010 · 统一权限标识

**问题**：`hasAnyAuthority('ORGANIZATION_VIEW','org:view')` 同时支持两套命名。

**修复方案**：选定一套命名规范（推荐 `domain:action` 小写命名空间风格，与 `notification:view` 等一致），写入 `docs/04-api/接口权限说明.md`，然后用 IDE 全局重构。

**实施**：本次只修 `PolicyController` 与与之类似的 4 处 `@PreAuthorize`，全局重构作为独立任务。

**验收标准**：

- [ ] `grep -rEn "hasAnyAuthority\('[A-Z_]+', *'[a-z_:]+'\)" promanage-api/src/main` 返回 0（混用消除）
- [ ] `接口权限说明.md` 含权限命名规范节

**估算工时**：0.3 人天（含文档）

---

## 5. 总体验收门

执行完上述所有 P0+P1+P2 修复后，须通过以下命令链：

```bash
# 1. 编译干净
mvn clean compile -q

# 2. 单元 + 集成测试全绿（含 Testcontainers / H2）
mvn -P integration verify -q

# 3. 契约测试 0 差集
mvn -pl promanage-api test -Dtest=FrontendApiContractTest -Dsurefire.failIfNoSpecifiedTests=false -q

# 4. 假数据残留扫描（必须全部返回 0）
grep -rEn "new ConcurrentHashMap|Pre-populate|AtomicLong.*ID_GEN" \
  promanage-api/src/main promanage-service/src/main \
  | grep -v Test | wc -l

# 5. fail loud 反例扫描（必须全部返回 0）
grep -rEn "catch \(Exception .*\) \{[^}]*Result\.success\(" \
  promanage-api/src/main/java/com/promanage/api/controller | wc -l

# 6. Controller 数与验收信号一致
ls promanage-api/src/main/java/com/promanage/api/controller/*.java | wc -l
# 期望：34（若 F-006 选 B）或 35（若 F-006 选 A）
```

| 命令 | 期望输出 |
|------|---------|
| `mvn -P integration verify` | `BUILD SUCCESS`，`Tests run: ≥240, Failures: 0, Errors: 0, Skipped: 0` |
| `FrontendApiContractTest` | `BUILD SUCCESS`，`target/frontend-backend-diff.md` 显示 `Mismatch count: 0` |
| 假数据扫描 | `0` |
| fail loud 反例扫描 | `0` |
| Controller 数 | `34` 或 `35`（与计划 §8 修正后值一致） |

---

## 6. 工时与里程碑（2026-05-29 重估）

| 阶段 | 任务 | 原估 | 新估 | 累计 | 备注 |
|------|------|------|------|------|------|
| **M0 / 已完成（无需投入）** | F-001 PolicyController 持久化 | 1.5d | **0d** | 0d | ✅ 数据层 + Service + Controller 改造均已落地 |
| | F-005 审计日志 payload 数据层 | 0.5d | **0d** | 0d | ✅ V1.0.27 已落地，仅 Controller 读取层待校验 |
| **M1 / 阻塞修复** | F-002 集成测试 CI 化 | 0.5d | 0.5d | 0.5d | pom.xml 仍无 `-P integration`，profile 需新建 |
| | F-001 残留：补 `PolicyControllerTest` + 清理 `@Tag` 文案 | — | 0.2d | 0.7d | 复核新增 |
| **M2 / 正确性修复** | F-003 全域 fail loud 清理（4 文件 / 34 处） | 0.5d | **1.5d** | 2.2d | 范围比初版宽 6 倍 |
| | F-004 DashboardServiceImpl 桩数据 | 0.5d | 0.5d | 2.7d | |
| **M3 / 质量与一致性** | F-005 残留：实体/Controller 读真实 payload + 测试 | 0.5d | 0.2d | 2.9d | 数据层已就位 |
| | F-006 WorkspaceLegacyAlias 决策 | 0.3d | 0.3d | 3.2d | |
| | F-007 InboxServiceImpl 分页下沉 | 1.0d | 1.0d | 4.2d | |
| | F-008 计划文档修正 | 0.1d | 0.1d | 4.3d | |
| **M4 / 清理** | F-009 PUT 别名删除 | 0.1d | 0.1d | 4.4d | |
| | F-010 权限标识统一（局部） | 0.3d | 0.3d | 4.7d | |
| **合计** | | **5.3d** | **4.7d** | | F-001/F-005 复用节省 1.8d，F-003 工作量上调 1.0d，净减 -0.6d |

**里程碑**（重排）：

- **M1 完成（D1）**：F-002 + F-001 残留 — 阻塞验收消除
- **M2 完成（D3）**：F-003 + F-004 — 全域 fail loud 清理 + Dashboard 桩数据剥离
- **M3 完成（D4.5）**：F-005/F-006/F-007/F-008 — 中等修复闭环
- **M4 完成（D5）**：F-009 + F-010 — 清理与文档

---

## 7. 风险与降级

| 风险 | 影响 | 应对 |
|------|------|------|
| F-001 数据库迁移在生产已运行实例上失败 | 新增表不影响存量，但 `ALTER` 需谨慎；本方案只 `CREATE TABLE` 风险低 | 上线前先 dry-run；保留旧 PolicyController 一周不删除（git tag 备份） |
| F-002 集成测试在 CI 跑不起来（Docker / Testcontainers 网络） | CI 时间从 30s 增至几分钟 | 单元测试与集成测试拆 job 并行；Testcontainers reuse 复用容器 |
| F-003 取消异常吞噬后某些前端调用 5xx 暴增 | 前端联调期可能"看起来变差" | 先在 staging 联调 1 天观察告警；前端补"无数据/错误"状态显示 |
| F-007 SQL 层分页改造引入回归 | InboxControllerTest 可能崩 | 完善 Test 覆盖（type=null / TASK / NOTIFICATION / APPROVAL 4 路径） |
| Mockito self-attach 阻塞（原计划遗留风险） | F-001~F-010 全部阻塞 | 先解决，参考 `TDD_FIX_DEVELOPMENT_PLAN.md`；若仍未解，本计划 Day 1 单独 spike |

---

## 8. 与原计划的关系

本修复方案**不替代** `INTEGRATION_REALIGNMENT_PLAN_2026-05-26.md`，而是其**真实性闭环补丁**。原计划标 `[x]` 的项 90% 是实质完成的，本方案修补的是剩余 10% 的"门面式完成"。

完成本方案后，建议在原计划 §8 验收信号末尾追加一行：

```
- [x] 修复方案 INTEGRATION_REALIGNMENT_FIX_PLAN_2026-05-28.md 全部 P0+P1+P2 项验收通过
```

---

## 9. 后续动作

1. **本方案完成后**，启动 `OpenSpec` 流程接入 Phase 11-12 真实业务（dashboard buildPipeline 真接 CI / agent console 接 AI Agent）
2. 在 `docs/adr/` 下登记两条决策记录：
   - `ADR-008-no-in-memory-fake-data-in-controllers.md`
   - `ADR-009-fail-loud-over-graceful-empty.md`
3. CI 加 lint 规则（PMD / Checkstyle）拒绝 `ConcurrentHashMap` + `static {}` 预置数据组合在 Controller 包内出现，永久防回归
