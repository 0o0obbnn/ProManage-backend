---
kind: 参考
status: 已废弃
updated: 2026-05-25
---

# ProManage 前后端联调测试用例（2026-05-25）

## 1. 测试目标
- 验证前端 `promanage-frontend`（3000）与后端 `promanage-backend`（8080）真实链路联通。
- 覆盖“全路由冒烟 + 核心深测”，确认请求命中 `/api/v1/*` 真实后端（非 mock）。
- 对失败场景保留可复现证据（网络请求、控制台、后端日志）。

## 2. 测试环境与前置
- 前端：`http://localhost:3000`
- 后端：`http://localhost:8080`
- Profile：`dev`
- Mock：`VITE_USE_MOCK=false`
- API 代理：`/api` 透传到 `http://localhost:8080`（不改写路径）
- 账号策略：本地 dev 多角色账号，密码不在文档明文记录（统一使用本地受控测试口令）

## 3. 账号与角色覆盖
| 用户名 | 角色 | 用途 |
|---|---|---|
| `admin` | `SUPER_ADMIN` + `ADMIN` | 全功能验证、系统管理台、审计、权限边界验证 |
| `exec_user` | `EXECUTIVE` | 高层工作台验证 |
| `pm_user` | `PRODUCT_MANAGER` | 产品经理工作台/项目链路验证 |
| `dev_user` | `DEVELOPER` | 开发工作台/任务与文档编辑链路验证 |
| `qa_user` | `QA` | 测试工作台与测试管理链路验证 |
| `vendor_user` | `EXTERNAL_VENDOR` | 外部供应商工作台、收件箱链路验证 |
| `auditor_user` | `EXTERNAL_AUDITOR` | 外部审计工作台与审计可见性验证 |
| `customer_user` | `EXTERNAL_CUSTOMER` | 外部客户工作台与只读链路验证 |

---

## 4. L1 全路由冒烟用例

### 用例 L1-001 公开路由可达性
- 用例ID：`L1-001`
- 前置条件：前后端均已启动；浏览器无登录态
- 步骤：
  1. 访问 `/login`、`/register`、`/forgot-password`、`/404`
  2. 记录页面加载状态和控制台报错
- 预期前端行为：页面可渲染，无阻塞性异常
- 预期后端请求：公开页面仅触发必要静态资源请求，不强制鉴权接口
- 通过标准：页面 `HTTP 200`，控制台无 P0 级脚本异常
- 证据项：页面快照、控制台日志

### 用例 L1-002 受保护路由未登录重定向
- 用例ID：`L1-002`
- 前置条件：无 token
- 步骤：
  1. 直接访问受保护路由（如 `/dashboard`、`/projects`、`/admin/audit`）
  2. 观察跳转
- 预期前端行为：重定向到 `/login`（携带 redirect 参数）
- 预期后端请求：不出现业务接口成功调用
- 通过标准：跳转一致，未出现“假登录态”
- 证据项：URL 跳转轨迹、network 请求列表

### 用例 L1-003 全业务路由可达性冒烟（登录态）
- 用例ID：`L1-003`
- 前置条件：`admin` 登录成功
- 步骤：
  1. 依次访问以下路由并等待页面稳定：
     - `/dashboard`, `/dashboard/exec`, `/dashboard/pm`, `/dashboard/dev`, `/dashboard/qa`
     - `/dashboard/ext-vendor`, `/dashboard/ext-auditor`, `/dashboard/ext-customer`
     - `/projects`, `/projects/1`
     - `/documents`, `/documents/1`, `/documents/1/edit`, `/documents/1/versions/diff`
     - `/tasks`, `/changes`, `/test`, `/test/bugs`
     - `/profile`, `/settings`
     - `/notifications`, `/notifications/settings`
     - `/search`, `/feed`
     - `/admin`, `/admin/organization`, `/admin/roles`, `/admin/policies`, `/admin/audit`
     - `/inbox`, `/inbox/approvals`
  2. 每个路由记录一次 network 核心请求（`xhr/fetch`）
- 预期前端行为：页面可渲染；无无限 loading；权限不足场景进入 `/403`
- 预期后端请求：命中 `/api/v1/*`，不出现 `/auth/login` mock 伪链路
- 通过标准：全部路由可解释（正常/403/404），且每页至少一条真实后端请求证据
- 证据项：路由访问清单、请求摘要、控制台错误列表

### 用例 L1-004 403/404 边界行为
- 用例ID：`L1-004`
- 前置条件：登录态与未登录态各一轮
- 步骤：
  1. 访问无权限页（例如普通角色访问 `/admin/audit`）
  2. 访问不存在路径（`/this-path-not-exist`）
- 预期前端行为：分别进入 `/403` 与 `/404`
- 预期后端请求：无异常重试风暴，无错误路径代理改写
- 通过标准：状态页行为稳定
- 证据项：页面快照、network 请求

---

## 5. L2 核心深测用例

### 用例 L2-AUTH-001 登录主链路（正向）
- 用例ID：`L2-AUTH-001`
- 前置条件：`admin` 账号可用
- 步骤：
  1. `POST /api/v1/auth/login`
  2. 携带 token 调用 `GET /api/v1/auth/me`
  3. 调用 `GET /api/v1/auth/permissions`
- 预期前端行为：进入工作台并建立登录态
- 预期后端请求：返回 `200 -> 200 -> 200`
- 通过标准：token 可用，用户与权限返回完整
- 证据项：请求/响应摘要、token 续用验证

### 用例 L2-AUTH-002 登录负向
- 用例ID：`L2-AUTH-002`
- 前置条件：无
- 步骤：
  1. 使用错误密码登录
- 预期前端行为：展示业务错误提示
- 预期后端请求：`POST /api/v1/auth/login` 返回 `401`（非 `500`）
- 通过标准：错误语义正确，无服务端异常
- 证据项：响应码、错误文案、后端日志片段

### 用例 L2-AUTH-003 CORS 与代理链路
- 用例ID：`L2-AUTH-003`
- 前置条件：前端 3000、后端 8080
- 步骤：
  1. 发送 `OPTIONS /api/v1/auth/login`（Origin=`http://localhost:3000`）
  2. 经前端代理发起登录 `POST http://localhost:3000/api/v1/auth/login`
- 预期前端行为：跨域预检和登录无阻塞
- 预期后端请求：预检 `200`，代理登录 `200`
- 通过标准：不出现 `/v1/*` 错误改写
- 证据项：preflight 请求、代理请求详情

### 用例 L2-PROJ-001 项目管理核心流
- 用例ID：`L2-PROJ-001`
- 前置条件：`pm_user` 登录
- 步骤：
  1. 访问 `/projects`
  2. 打开项目详情 `/projects/:id`
- 预期前端行为：列表和详情可加载
- 预期后端请求：`GET /api/v1/projects`、`GET /api/v1/projects/{id}`
- 通过标准：请求成功或明确业务空态，无 500
- 证据项：network 摘要、页面状态

### 用例 L2-DOC-001 文档链路
- 用例ID：`L2-DOC-001`
- 前置条件：`dev_user` 登录
- 步骤：
  1. 访问 `/documents`
  2. 打开 `/documents/:id`、`/documents/:id/edit`
- 预期前端行为：文档页可渲染，编辑页可进入
- 预期后端请求：`/api/v1/documents*` 相关接口被触发
- 通过标准：关键接口非 mock、非 5xx
- 证据项：请求详情、控制台日志

### 用例 L2-TASK-001 任务与变更链路
- 用例ID：`L2-TASK-001`
- 前置条件：`dev_user` 或 `qa_user` 登录
- 步骤：
  1. 访问 `/tasks`、`/changes`
- 预期前端行为：页面数据可加载或返回可解释空态
- 预期后端请求：`/api/v1/tasks*`、`/api/v1/change-requests*`
- 通过标准：接口命中真实后端且行为稳定
- 证据项：请求摘要

### 用例 L2-NOTI-001 通知中心链路
- 用例ID：`L2-NOTI-001`
- 前置条件：任一登录用户
- 步骤：
  1. 访问 `/notifications`
  2. 访问 `/notifications/settings`
- 预期前端行为：通知列表与设置页可渲染
- 预期后端请求：`/api/v1/notifications*`
- 通过标准：请求成功或空态可解释
- 证据项：network、页面快照

### 用例 L2-ADMIN-001 系统管理台链路
- 用例ID：`L2-ADMIN-001`
- 前置条件：`admin` 登录
- 步骤：
  1. 访问 `/admin/audit` 并触发详情查看
  2. 访问 `/admin/organization`、`/admin/roles`、`/admin/policies`
- 预期前端行为：可访问管理页，不被误判 403
- 预期后端请求：`/api/v1/admin/*` 请求返回可解释结果（200/业务空态）
- 通过标准：链路可达，鉴权正确
- 证据项：请求响应摘要、权限返回

### 用例 L2-INBOX-001 收件箱与审批链路
- 用例ID：`L2-INBOX-001`
- 前置条件：`vendor_user` 或 `pm_user` 登录
- 步骤：
  1. 访问 `/inbox`、`/inbox/approvals`
  2. 执行审批动作（approve/reject/reassign）至少一项
- 预期前端行为：列表加载正常，动作有明确反馈
- 预期后端请求：`/api/v1/inbox/*` 请求命中真实后端
- 通过标准：动作请求返回可解释结果（成功或明确业务失败）
- 证据项：动作请求详情、页面反馈

---

## 6. 结果记录模板
- 用例ID：
- 执行时间：
- 执行人/工具：
- 结果：`PASS` / `FAIL` / `BLOCKED`
- 现象：
- 网络证据：
- 控制台证据：
- 后端日志证据：
- 处理结论：
