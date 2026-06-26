---
kind: 参考
status: 已废弃
updated: 2026-05-25
---

# Chrome 联调证据快照（R4，2026-05-25）

## 会话基线
- 浏览器：`@chrome`
- 起始页面：`http://localhost:3000/dashboard`
- 登录账号：`admin`（本地联调账号）

## 关键网络证据
1. `POST /api/v1/auth/login` -> `200`
2. `GET /api/v1/auth/permissions` -> `200`
3. `GET /api/v1/dashboard/dev/task-flow`（修复前）-> `401`
   - 现象：请求未携带 `Authorization`，响应 `Authentication failed: Full authentication is required...`
4. `GET /api/v1/workspaces/personalized-cards?role=ROLE_DEVELOPER` -> `500`
5. `GET /api/v1/dashboard/pm/feedback-aggregate` -> `500`
6. `GET /api/v1/admin/roles` -> `500`

## 修复回归（R5）
1. 修复内容：`DevWorkbench` 改为走统一 API 客户端（axios 拦截器带 token）。
2. `GET /api/v1/dashboard/dev/task-flow`（修复后）-> `500`
   - 现象：请求头已包含 `Authorization: Bearer ...`，不再是鉴权 `401`。
   - 结论：前端鉴权头缺失问题已修复，当前阻塞转为后端业务 `500`。

## 关键页面行为证据
1. 点击侧边栏“用户管理”后跳转 `http://localhost:3000/404`
2. 从角色页点击 `http://localhost:3000/projects` 后会话回落到 `http://localhost:3000/login`

## 控制台证据
- `Failed to load resource: the server responded with a status of 401 (Unauthorized)`
- `未配置 VITE_SENTRY_DSN，监控系统未启动`（warn）
