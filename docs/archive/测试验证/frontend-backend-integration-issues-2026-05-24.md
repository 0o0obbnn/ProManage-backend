---
kind: 参考
status: 已废弃
updated: 2026-05-24
---

# ProManage 前后端联调问题记录（2026-05-24）

## 1. 联调范围与结论
- 联调日期：2026-05-24 ~ 2026-05-25（Asia/Shanghai）
- 范围：本地 `promanage-frontend`（3000）与 `promanage-backend`（8080）登录主链路
- 目标链路：`POST /api/v1/auth/login` -> `GET /api/v1/auth/me` -> `GET /api/v1/auth/permissions`
- 最终结论：登录主链路已打通；前端代理已命中真实后端；关键阻塞已清理并可复现/可验证。

## 2. 运行基线
- 前端：`http://localhost:3000`
- 后端：`http://localhost:8080`
- 后端 profile：`dev`
- 本地验证时间点：2026-05-25 00:10:19

---

## 问题 01
- 编号：INT-2026-05-24-01
- 现象：前端登录“伪成功”，`/auth/login` 返回 mock token，未触达真实后端。
- 复现步骤：
  1. 启动前端 dev。
  2. 发起登录请求。
- 实际结果：命中 mock 路径，返回非真实后端 token。
- 预期结果：登录请求应命中后端 `POST /api/v1/auth/login`。
- 根因：`VITE_USE_MOCK=true` 且 `viteMockServe.enable=true`，mock 覆盖真实链路。
- 修复方案：
  1. `promanage-frontend/.env.development` 调整为 `VITE_USE_MOCK=false`。
  2. `vite.config.ts` 改为由 `VITE_USE_MOCK` 控制 mock 开关。
- 验证结果：`POST http://localhost:3000/auth/login` 返回 `404`（不再走 mock）；`POST http://localhost:3000/api/v1/auth/login` 返回真实后端响应。
- 状态：已修复

## 问题 02
- 编号：INT-2026-05-24-02
- 现象：前端代理把 `/api/v1/*` 错改写为 `/v1/*`，导致 401。
- 复现步骤：
  1. 前端通过代理请求 `/api/v1/auth/login`。
- 实际结果：后端收到 `/v1/auth/login`，返回 `401 Unauthorized`。
- 预期结果：应保持 `/api/v1/auth/login` 原路径。
- 根因：Vite `/api` 代理存在 `rewrite(path.replace(/^\/api/, ''))`。
- 修复方案：移除 `/api` 代理 rewrite，仅转发不改写路径。
- 验证结果：
  - `POST http://localhost:3000/api/v1/auth/login` 成功命中真实后端；
  - `POST http://localhost:8080/v1/auth/login` 仍为 `401`（用于反证错误路径不应出现）。
- 状态：已修复

## 问题 03
- 编号：INT-2026-05-24-03
- 现象：后端登录接口 `POST /api/v1/auth/login` 初始阶段返回 `500`。
- 复现步骤：
  1. 启动后端后请求登录接口（正确/错误密码均触发异常）。
- 实际结果：返回 `500`，日志出现数据库对象缺失与映射异常。
- 预期结果：正确密码返回 `200` + token，错误密码返回 `401`。
- 根因：本地 `dev(H2)` 启动为“空库”，且认证链路依赖表/字段不完整（含租户字段注入场景）。
- 修复方案：
  1. 新增 `promanage-api/src/main/resources/db/h2/dev-auth-bootstrap.sql`，为联调链路补齐最小可运行 schema + seed（admin/role/permission 等）。
  2. 补齐与多租户拦截器兼容的 `organization_id` 等字段。
  3. 修正审计表主键列名兼容（`audit_id`）。
  4. 将 `RoleMapper.xml`、`PermissionMapper.xml` 中排序字段改为 `created_at`。
- 验证结果（2026-05-25 00:10:19）：
  - `POST /api/v1/auth/login`（admin/admin123）=> `200`；
  - `POST /api/v1/auth/login`（错误密码）=> `401`；
  - `GET /api/v1/auth/me`（Bearer token）=> `200`；
  - `GET /api/v1/auth/permissions`（Bearer token）=> `200`。
- 状态：已修复

## 问题 04
- 编号：INT-2026-05-24-04
- 现象：`/actuator/health` 对外表现 `DOWN`，干扰联调诊断。
- 复现步骤：
  1. 调用 `GET /actuator/health`。
- 实际结果：历史阶段出现 `DOWN`（Mail 健康项失败、诊断噪音）。
- 预期结果：联调环境下健康检查应能反映核心链路可用性，不被无关外部依赖噪音主导。
- 根因：dev 环境邮件健康项在未配置凭据时失败。
- 修复方案：`application-dev.yml` 关闭 `management.health.mail.enabled`。
- 验证结果：`GET /actuator/health` 返回 `200` 且 `status=UP`。
- 状态：已修复

## 问题 05
- 编号：INT-2026-05-24-05
- 现象：受控启动阶段出现 `NotificationMapper.xml` 解析失败，应用无法稳定拉起。
- 复现步骤：
  1. 构建并启动后端。
- 实际结果：Mapper XML 解析异常，启动失败。
- 预期结果：后端可稳定启动并监听 8080。
- 根因：XML 中比较运算符未转义（如 `<>`、`<=`）。
- 修复方案：对 `NotificationMapper.xml` 中相关比较符进行 XML 转义（`&lt;&gt;`、`&lt;=`）。
- 验证结果：应用可正常启动，出现 `Tomcat started on port 8080`。
- 状态：已修复

## 问题 06
- 编号：INT-2026-05-24-06
- 现象：受控启动时 8080 被历史 Java 进程占用，导致新进程启动失败。
- 复现步骤：
  1. 启动新后端实例。
- 实际结果：报错 `Port 8080 was already in use`。
- 预期结果：使用本次会话可控进程独占 8080。
- 根因：残留旧进程未回收。
- 修复方案：启动前统一做端口探测并停止占用进程；新增/完善 preflight 脚本路径解析能力。
- 验证结果：后端在可控会话中稳定监听 8080。
- 状态：已修复

## 问题 07
- 编号：INT-2026-05-24-07
- 现象：`admin` 账号密码哈希与 `admin123` 不匹配，正确密码返回 401。
- 复现步骤：
  1. 调用 `POST /api/v1/auth/login` 使用 `admin/admin123`。
- 实际结果：返回 `401 用户名或密码错误`。
- 预期结果：返回 `200` 并生成 token。
- 根因：dev seed 中历史哈希与当前预期口令不一致。
- 修复方案：更新 dev bootstrap 中 admin BCrypt 哈希为当前校验通过值。
- 验证结果：`admin/admin123` 返回 `200` 且可继续访问 `me/permissions`。
- 状态：已修复

---

## 3. 最终验收记录（2026-05-25 00:10:19）
- `POST http://localhost:8080/api/v1/auth/login`（admin/admin123）=> `200`
- `POST http://localhost:8080/api/v1/auth/login`（wrong-password）=> `401`
- `GET http://localhost:8080/api/v1/auth/me`（Bearer）=> `200`
- `GET http://localhost:8080/api/v1/auth/permissions`（Bearer）=> `200`
- `OPTIONS http://localhost:8080/api/v1/auth/login`（Origin: `http://localhost:3000`）=> `200`
- `POST http://localhost:3000/api/v1/auth/login` => `200`（前端代理真实后端）
- `POST http://localhost:3000/auth/login` => `404`（不再走 mock）
- `GET http://localhost:8080/actuator/health` => `200`, `status=UP`

## 4. 相关改动文件（本轮）
- `promanage-frontend/vite.config.ts`
- `promanage-frontend/.env.development`
- `promanage-frontend/src/api/modules/auth.ts`
- `promanage-frontend/src/api/request.ts`
- `promanage-frontend/README.md`
- `promanage-backend/scripts/integration-preflight.sh`
- `promanage-backend/promanage-service/src/main/resources/mapper/NotificationMapper.xml`
- `promanage-backend/promanage-service/src/main/resources/mapper/RoleMapper.xml`
- `promanage-backend/promanage-service/src/main/resources/mapper/PermissionMapper.xml`
- `promanage-backend/promanage-service/src/main/resources/mapper/UserRoleMapper.xml`
- `promanage-backend/promanage-api/src/main/resources/application-dev.yml`
- `promanage-backend/promanage-api/src/main/resources/db/h2/dev-auth-bootstrap.sql`

---

## 5. 2026-05-25 执行批次（全路由冒烟 + 核心深测）

### 5.1 执行摘要
- 执行时间：2026-05-25 00:19 ~ 01:17（Asia/Shanghai）
- 执行方式：
  - `@chrome` 手工抽样：登录、项目、通知、搜索、Feed、Dashboard
  - Playwright 自动冒烟：`33` 条核心路由遍历（admin登录态）
- 关键结果（修复后最终一轮）：
  - 路由总数：`33`
  - 导航级失败：`0`
  - 最终落在 `/403`：`1`（`/403` 本身）
  - 触发 `xhr/fetch` 请求路由：`25`
  - 含 `500` 响应路由：`17`
  - 含 `401` 响应路由：`3`

### 5.2 本批次新增问题

## 问题 08
- 编号：INT-2026-05-25-08
- 现象：`admin` 登录后访问权限路由（如 `/projects`）被前端误判为 `403`。
- 复现步骤：
  1. 登录 `admin`。
  2. 访问 `/projects`。
- 实际结果：跳转 `/403`，且未触发对应业务请求。
- 预期结果：具备管理员权限时应进入页面并向后端发起真实请求。
- 根因：前端 `hasPermission` 仅将 `ROLE_SUPER_ADMIN` 视为超级权限；本地角色码存在 `ADMIN/SUPER_ADMIN`（无 `ROLE_` 前缀）时被误判。
- 修复方案：扩展前端权限短路条件，兼容 `ADMIN/SUPER_ADMIN` 与 `ROLE_*` 形式。
- 验证结果：修复后 `/projects` 可进入并触发 `GET /api/v1/projects*` 请求。
- 状态：已修复

## 问题 09
- 编号：INT-2026-05-25-09
- 现象：通知页最初返回 `403`，导致通知中心不可用。
- 复现步骤：
  1. 登录 `admin`。
  2. 访问 `/notifications`。
- 实际结果：`GET /api/v1/notifications` 返回 `403`。
- 预期结果：管理员可访问通知列表。
- 根因：本地 dev seed 缺失 `notification:view/update/delete` 权限映射。
- 修复方案：在 `dev-auth-bootstrap.sql` 补齐通知权限及管理员角色映射。
- 验证结果：`GET /api/v1/notifications?page=1&pageSize=20 => 200`。
- 状态：已修复

## 问题 10
- 编号：INT-2026-05-25-10
- 现象：搜索页触发用户列表请求时出现 `403`。
- 复现步骤：
  1. 登录 `admin`。
  2. 访问 `/search`。
- 实际结果：`GET /api/v1/users?page=1&pageSize=100 => 403`。
- 预期结果：搜索侧栏用户数据可加载。
- 根因：后端用户列表接口要求 `user:list`，本地 seed 仅有 `user:view`。
- 修复方案：补齐 `user:list` 权限并映射到管理员角色。
- 验证结果：`GET /api/v1/users?page=1&pageSize=100 => 200`。
- 状态：已修复

## 问题 11
- 编号：INT-2026-05-25-11
- 现象：多个前端调用接口返回 `500`，后端日志为 `NoResourceFoundException`。
- 复现步骤：
  1. 访问 `/feed`、`/notifications/settings`、`/dashboard`。
  2. 观察 network 与后端错误日志。
- 实际结果：
  - `/api/v1/feed` => `500`
  - `/api/v1/notifications/settings` => `500`
  - `/api/v1/notifications/rules` => `500`
  - `/api/v1/workspaces/personalized-cards` => `500`（R6 已修复）
  - `/api/v1/dashboard/dev/task-flow` => `401/500`（R5/R6 已修复）
- 预期结果：接口存在并返回可解释业务结果。
- 根因：前端调用路径与后端已实现接口不一致（部分接口缺失），且全局异常处理将 `NoResourceFoundException` 包装为 `500`，放大诊断噪音。
- 修复方案：已部分修复。新增联调兼容控制器补齐 `dashboard/dev/task-flow`、`dashboard/pm/feedback-aggregate`、`workspaces/personalized-cards`；其余缺失接口继续待补齐。
- 验证结果：`R6` 通过 curl 回归，上述 3 个接口返回 `200`。
- 状态：部分修复（P0）

## 问题 12
- 编号：INT-2026-05-25-12
- 现象：通知摘要定时任务持续报错，污染联调日志。
- 复现步骤：
  1. 启动 dev 环境后等待定时任务触发。
  2. 观察后端错误日志。
- 实际结果：`NotificationMapper.findDispatchableDigestCandidates` 在 H2 下报 `Cannot parse "INTERVAL" constant "1 minute"`。
- 预期结果：定时任务在 dev 环境无语法错误。
- 根因：SQL 中 `INTERVAL '1 minute'` 与 H2 方言不兼容。
- 修复方案：待修复（按方言适配 SQL 或 dev 下禁用该调度任务）。
- 验证结果：错误可重复出现。
- 状态：待修复（P1）

## 问题 13
- 编号：INT-2026-05-25-13
- 现象：工作台请求 `GET /api/v1/dashboard/dev/task-flow` 返回 `401`。
- 复现步骤：
  1. `admin` 登录后进入 `/dashboard`。
  2. 观察 Network 请求 `dashboard/dev/task-flow`。
- 实际结果：请求返回 `401`，响应为 `Full authentication is required`。
- 预期结果：携带登录态并返回工作台数据。
- 根因：前端该请求使用原生 `fetch('/api/v1/dashboard/dev/task-flow')`，未走统一请求拦截器，未附带 `Authorization`。
- 修复方案：改为统一 API 客户端调用，复用 token 注入逻辑。
- 验证结果：已修复，`DevWorkbench` 改为统一 API 客户端后，请求携带 `Authorization`，不再出现 `401`。
- 状态：已修复

## 问题 17
- 编号：INT-2026-05-25-17
- 现象：`GET /api/v1/dashboard/dev/task-flow` 在携带 token 后返回 `500`。
- 复现步骤：
  1. 登录 `admin`。
  2. 进入 `/dashboard`，抓取 `dev/task-flow` 请求。
- 实际结果：请求头包含 `Authorization`，响应状态为 `500`。
- 预期结果：返回 `200` 与 Dev 工作台任务流数据。
- 根因：后端业务实现异常（鉴权已通过，错误下沉为服务端 `500`）。
- 修复方案：排查后端 `dashboard/dev/task-flow` 对应控制器/服务实现及依赖数据完整性。
- 验证结果：`R6` 回归已返回 `200`。
- 状态：已修复

## 问题 14
- 编号：INT-2026-05-25-14
- 现象：点击侧边栏“用户管理”直接跳转 `404`。
- 复现步骤：
  1. 登录后进入 `/dashboard`。
  2. 点击侧边栏“用户管理”。
- 实际结果：跳转到 `/404`。
- 预期结果：进入用户管理页并发起对应后端请求。
- 根因：导航入口与实际路由注册不一致（入口存在，但目标路由未正确注册或映射错误）。
- 修复方案：统一侧边栏菜单配置与路由表，增加菜单-路由一致性测试。
- 验证结果：`@chrome` 复测稳定复现。
- 状态：待修复（P1）

## 问题 15
- 编号：INT-2026-05-25-15
- 现象：角色管理页请求 `GET /api/v1/admin/roles` 返回 `500`。
- 复现步骤：
  1. 登录后访问 `/admin/roles`。
  2. 观察 Network 请求 `/api/v1/admin/roles`。
- 实际结果：接口返回 `500`，页面显示“暂无角色数据”。
- 预期结果：角色列表返回 `200` 并展示数据。
- 根因：前端调用 `/api/v1/admin/*` 路由，但后端未提供对应接口实现（契约不一致）。
- 修复方案：统一后台管理 API 契约（前端改路径或后端补齐控制器）。
- 验证结果：`@chrome` 复测稳定复现。
- 状态：待修复（P0）

## 问题 16
- 编号：INT-2026-05-25-16
- 现象：从角色页跳转 `/projects` 后会话回落到 `/login`。
- 复现步骤：
  1. 登录后访问 `/admin/roles`。
  2. 点击侧边导航“项目矩阵”（`/projects`）。
- 实际结果：页面跳转到 `/login`。
- 预期结果：保持登录态并进入项目页。
- 根因：待定位（疑似路由守卫中的用户信息刷新失败后触发登出分支）。
- 修复方案：待修复（补充守卫日志并定位 `fetchUserInfo/fetchUserPermissions` 失败链路）。
- 验证结果：`@chrome` 复测可复现。
- 状态：待修复（P1）

### 5.3 证据索引（2026-05-25）
- `promanage-backend/docs/testing/evidence/preflight-2026-05-25.txt`
- `promanage-backend/docs/testing/evidence/route-smoke-admin-2026-05-25.json`
- `promanage-backend/docs/testing/evidence/route-smoke-admin-2026-05-25-r2.json`
- `promanage-backend/docs/testing/evidence/route-smoke-admin-2026-05-25-r3.json`
- `promanage-backend/docs/testing/evidence/route-smoke-admin-requests-2026-05-25-r3.txt`
- `promanage-backend/docs/testing/evidence/chrome-r4-notes-2026-05-25.md`
- `promanage-backend/docs/testing/evidence/curl-r6-compat-endpoints-2026-05-25.txt`
- `promanage-backend/docs/testing/permission-contract-2026-05-25.md`

### 5.4 本批次新增改动文件
- `promanage-backend/promanage-api/src/main/resources/db/h2/dev-auth-bootstrap.sql`
- `promanage-frontend/src/stores/modules/user.ts`
- `promanage-backend/docs/testing/frontend-backend-test-cases-2026-05-25.md`
- `promanage-frontend/src/router/index.ts`
- `promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/ProjectController.java`
- `promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/ChangeRequestController.java`
- `promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/TestCaseController.java`
- `promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/OrganizationController.java`
- `promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/LicenseController.java`
- `promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/FrontendIntegrationCompatController.java`
- `promanage-backend/docs/testing/permission-contract-2026-05-25.md`

## 6. R9 状态更新（2026-05-25 10:37 CST）

### 6.1 问题状态变更
- `INT-2026-05-25-11`：由“部分修复（P0）”更新为“已修复”。
  - 验证：全路由冒烟中 `feed`、`notifications/settings`、`dashboard/*`、`admin/*` 不再出现 `5xx`。
- `INT-2026-05-25-14`：由“待修复（P1）”更新为“已修复”。
  - 修复：新增前端路由 `admin/users` 与页面 `src/views/admin/Users.vue`。
  - 验证：`/admin/users` 可达，且触发 `GET /api/v1/users?page=1&pageSize=20 => 200`。
- `INT-2026-05-25-15`：由“待修复（P0）”更新为“已修复”。
  - 验证：`GET /api/v1/admin/roles => 200`，`GET /api/v1/admin/roles/1/permissions => 200`。
- `INT-2026-05-25-16`：由“待修复（P1）”更新为“已修复”。
  - 验证：专项复测 `admin/roles -> /projects`，最终 URL 为 `/projects`，未回落 `/login`。

### 6.2 仍需跟进（非阻塞）
- 控制台噪音 1：`documents/1/edit` 页 TinyMCE 外链脚本被 CSP 阻止。
- 控制台噪音 2：`search` 页默认空查询触发 `GET /api/v1/search` 返回 `400`。
- 控制台噪音 3：`projects` 页偶发 `CanceledError`（请求取消）日志。

### 6.3 R9 证据索引
- `promanage-backend/docs/testing/evidence/ui-route-smoke-r8-2026-05-25.json`（10:37 更新版，含 `/admin/users`）
- `promanage-backend/docs/testing/evidence/api-smoke-r7-2026-05-25.txt`（10:32 更新版）
- `promanage-backend/docs/testing/evidence/chrome-r9-notes-2026-05-25.md`
