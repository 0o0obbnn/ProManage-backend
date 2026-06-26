---
kind: 参考
status: 已废弃
updated: 2026-05-25
---

# ProManage 前后端联调执行结果（2026-05-25）

## 1. 执行范围
- 用例来源：`frontend-backend-test-cases-2026-05-25.md`
- 执行环境：本地 `frontend:3000` + `backend:8080`（dev）
- 执行方式：`@chrome` 抽样 + Playwright 全路由冒烟

## 2. 用例执行结果
| 用例ID | 结果 | 结论 |
|---|---|---|
| L1-001 | PASS | 登录/注册/忘记密码/404 页面可达 |
| L1-002 | PASS | 未登录访问受保护页可重定向至登录 |
| L1-003 | FAIL | 路由可达但多接口返回 401/500（见问题 11） |
| L1-004 | PASS | 403/404 边界行为符合预期 |
| L2-AUTH-001 | PASS | `login -> me -> permissions` 主链路可用 |
| L2-AUTH-002 | PASS | 错误密码返回 `401`，非 `500` |
| L2-AUTH-003 | PASS | CORS 预检与代理登录可用 |
| L2-PROJ-001 | FAIL | `/api/v1/projects*` 返回 `403`（权限码契约不一致） |
| L2-DOC-001 | FAIL | 文档链路存在权限/接口契约不一致导致的阻塞 |
| L2-TASK-001 | FAIL | `/tasks`、`/changes` 相关请求存在 500 |
| L2-NOTI-001 | PARTIAL PASS | `/notifications` 已恢复 `200`；`/notifications/settings` 仍 `500` |
| L2-ADMIN-001 | FAIL | admin 部分页面链路仍有 500（如审计/角色相关） |
| L2-INBOX-001 | FAIL | inbox/approvals 仍有 500，需后端补齐 |

## 3. 统计（最终回归轮）
- 路由冒烟总数：`33`
- 导航失败：`0`
- 含 API 请求路由：`25`
- 含 `500` 路由：`17`
- 含 `401` 路由：`3`

## 4. 关键修复与剩余阻塞
- 已修复：
  - 前端 `ADMIN/SUPER_ADMIN` 权限短路兼容（消除误判 403）
  - 本地 seed 补齐 `notification:*` 与 `user:list` 权限
  - 权限契约兼容改造（`project/change/test/organization` 新旧权限码并存）
- 待修复：
  - 部分入口仍存在会话回落到登录页的问题（路由切换后状态不稳定）
  - 多个接口缺失导致 `NoResourceFoundException` 被包装为 `500`
  - H2 下通知摘要任务 SQL 方言不兼容（`INTERVAL '1 minute'`）

## 5. 证据文件
- `docs/testing/evidence/preflight-2026-05-25.txt`
- `docs/testing/evidence/runtime-baseline-2026-05-25.txt`
- `docs/testing/evidence/route-smoke-admin-2026-05-25-r3.json`
- `docs/testing/evidence/route-smoke-admin-requests-2026-05-25-r3.txt`
- `docs/testing/evidence/chrome-r4-notes-2026-05-25.md`
- `docs/testing/permission-contract-2026-05-25.md`

## 6. R4 增量结果（@chrome）
- `POST /api/v1/auth/login`、`GET /api/v1/auth/permissions`：`200`
- `GET /api/v1/dashboard/dev/task-flow`：
  - 修复前：`401`（前端直接 fetch，未带 token）
  - 修复后：`500`（请求已携带 `Authorization`，阻塞转为后端业务错误）
- `GET /api/v1/workspaces/personalized-cards`：`500`
- `GET /api/v1/dashboard/pm/feedback-aggregate`：`500`
- `GET /api/v1/admin/roles`：`500`
- UI 行为异常：
  - 侧边栏“用户管理”跳转 `404`
  - 从角色页进入 `/projects` 后会话回落到 `/login`

## 7. R6 增量结果（后端兼容接口回归）
- 新增后端联调兼容接口：
  - `GET /api/v1/dashboard/dev/task-flow`
  - `GET /api/v1/dashboard/pm/feedback-aggregate`
  - `GET /api/v1/workspaces/personalized-cards`
  - `POST /api/v1/workspaces/personalized-cards/order`
- 回归结果（携带真实 token）：
  - `GET /api/v1/dashboard/dev/task-flow`：`200`
  - `GET /api/v1/dashboard/pm/feedback-aggregate`：`200`
  - `GET /api/v1/workspaces/personalized-cards?role=ROLE_DEVELOPER`：`200`
- 证据：
  - `docs/testing/evidence/curl-r6-compat-endpoints-2026-05-25.txt`

## 8. R8 最终收敛结果（2026-05-25 10:29 CST）
- 执行方式：
  - 受控进程重启后回归（frontend dev + backend dev）
  - API 烟测：`scripts/smoke-api-r7.sh`
  - UI 全路由冒烟：`.tmp-ui-smoke.mjs`（31 路由）
- 结果统计：
  - 路由总数：`31`
  - 导航失败：`0`
  - 含 API 请求路由：`25`
  - 含 `5xx` 路由：`0`
  - 含 `401` 路由：`0`
  - 含 `403` 路由：`0`
  - 关键交互：`approvalsApprove=DONE`，`approvalsReassign=DONE`
- 通过结论：
  - 登录、权限、项目、文档、任务、测试、通知、管理台、收件箱核心链路均可命中真实后端并返回预期状态码。

## 9. R8 修复项（新增）
1. 前端 API 基址统一补齐
- `src/api/modules/task.ts`：补齐 `/api/v1/sprints`、`/api/v1/tasks/stats`、`/api/v1/tasks/tags` 等路径。
- `src/api/modules/test.ts`：补齐 `/api/v1/test/*` 路径。

2. 后端兼容接口补齐（联调阶段）
- `FrontendIntegrationCompatController` 新增：
  - `GET /api/v1/sprints`
  - `GET /api/v1/tasks/stats`
  - `GET /api/v1/tasks/tags`
  - `GET /api/v1/test/cases`
  - `GET /api/v1/test/statistics`

3. 前端健壮性修复
- `src/views/document/Diff.vue` + `src/api/modules/document.ts`：版本列表结构归一化，消除 `versions.map/find is not a function`。
- `src/composables/useChangeView.ts`：`truncate` 增加空值防御。
- `src/views/change/index.vue`：`impact/modules/approvals` 相关渲染空值防御，消除运行时崩溃。

## 10. R8 仍需跟进（非阻塞）
- `documents/1/edit` 页 TinyMCE 外链脚本受 CSP 阻止（控制台 error，非核心联调链路阻塞）。
- `search` 页默认空查询触发 `GET /api/v1/search` 返回 `400`（业务校验导致，建议前端无关键词时不自动请求）。
- 项目页偶发 `CanceledError`（请求取消）日志噪音，未导致功能失败。

## 11. 证据文件（最终）
- `docs/testing/evidence/api-smoke-r7-2026-05-25.txt`
- `docs/testing/evidence/ui-route-smoke-r8-2026-05-25.json`

## 12. R9 收口复测（2026-05-25 10:37 CST）
- 新增修复：
  - 补齐前端缺失路由与页面：`/admin/users`（此前点击“用户管理”落 `404`）。
  - 新增页面：`src/views/admin/Users.vue`，可真实触发 `GET /api/v1/users`。
- 复测结果：
  - `/admin/users`：`200` 路由可达，页面请求 `GET /api/v1/users?page=1&pageSize=20 => 200`。
  - 全路由冒烟（更新后 32 路由）：`navErrors=0`，`with5xx=0`，`with401=0`，`with403=0`。
  - 审批关键交互：`approvalsApprove=DONE`，`approvalsReassign=DONE`。
- 当前通过结论（以 R9 为准）：
  - `L1` 全部 PASS；
  - `L2` 认证/项目/文档/任务/通知/管理台/收件箱主链路均 PASS；
  - “用户管理”从阻塞项转为 PASS。
- R9 证据补充：
  - `docs/testing/evidence/ui-route-smoke-r8-2026-05-25.json`（10:37 更新，已含 `/admin/users`）
  - `docs/testing/evidence/chrome-r9-notes-2026-05-25.md`
