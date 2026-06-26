---
kind: 参考
status: 已废弃
updated: 2026-06-18
role: history
authority: backend
superseded_by: ../../../04-接口/README.md
---

# API清单-系统管理台与协作收件箱

> 本文包含已实现与规划端点的混合清单，不能继续作为 API 契约。当前机器契约以 `04-接口/openapi.yaml` 为准；未进入 OpenAPI 的能力视为规划缺口。

> **提升说明**：本文档于 2026-05-24 由前端执行集成清单提升为后端权威 API 契约。错误码已从前端语义编码（SYS-0401、POL-4001 等）统一为后端数字编码体系（20001、30005 等），权限角色已对齐至 4 角色 RBAC 模型。

- 文档类型：后端权威 API 契约
- 版本：v1.0
- 创建日期：2026-05-24
- 前端集成规范：`../../promanage-frontend/docs/04-接口/API集成规范.md`
- 权威 OpenAPI 规格：`openapi.yaml`
- 关联文档：`错误码规范.md`、`接口权限说明.md`

---

## 1. 约定

1. 路径统一使用 `/api/v1` 前缀。
2. 写接口必须声明权限编码（`@PreAuthorize` + 权限码）。
3. 高风险动作必须支持二次确认字段（`confirmToken`）。
4. 所有接口返回统一 `Result<T>` 格式。
5. 权限角色：SUPER_ADMIN / ORG_ADMIN / PROJECT_ADMIN / PROJECT_MEMBER。

## 2. 系统管理台 API

### 2.1 组织与成员

| 能力 | Method | Path | 权限编码 | 最低角色 | 说明 |
|------|--------|------|----------|----------|------|
| 组织成员列表 | GET | `/api/v1/admin/organizations/{orgId}/members` | `org:view` | ORG_ADMIN | 成员页列表/筛选 |
| 更新成员状态 | PATCH | `/api/v1/admin/organizations/{orgId}/members/{userId}/status` | `org:update` | ORG_ADMIN | 启停账号 |
| 更新成员角色 | PATCH | `/api/v1/admin/organizations/{orgId}/members/{userId}/role` | `org:update` | SUPER_ADMIN | 变更成员角色（触发审计） |

### 2.2 角色与权限

| 能力 | Method | Path | 权限编码 | 最低角色 | 说明 |
|------|--------|------|----------|----------|------|
| 角色列表 | GET | `/api/v1/admin/roles` | `role:view` | SUPER_ADMIN | 角色页左侧列表 |
| 角色权限详情 | GET | `/api/v1/admin/roles/{roleId}/permissions` | `role:view` | SUPER_ADMIN | 权限矩阵加载 |
| 更新角色权限 | PUT | `/api/v1/admin/roles/{roleId}/permissions` | `role:assign_permission` | SUPER_ADMIN | 保存矩阵（需 confirmToken） |

### 2.3 策略中心

| 能力 | Method | Path | 权限编码 | 最低角色 | 说明 |
|------|--------|------|----------|----------|------|
| 策略列表 | GET | `/api/v1/admin/policies` | `policy:view` | PROJECT_ADMIN | 策略中心列表 |
| 创建策略 | POST | `/api/v1/admin/policies` | `policy:create` | SUPER_ADMIN | 新建策略 |
| 更新策略 | PUT | `/api/v1/admin/policies/{policyId}` | `policy:update` | SUPER_ADMIN | 编辑策略 |
| 启停策略 | PATCH | `/api/v1/admin/policies/{policyId}/status` | `policy:update` | SUPER_ADMIN | 策略启停 |

### 2.4 审计中心

| 能力 | Method | Path | 权限编码 | 最低角色 | 说明 |
|------|--------|------|----------|----------|------|
| 审计日志检索 | GET | `/api/v1/admin/audit-logs` | `audit:view` | SUPER_ADMIN | 审计列表查询 |
| 审计详情 | GET | `/api/v1/admin/audit-logs/{logId}` | `audit:view` | SUPER_ADMIN | 审计回放详情 |

## 3. 协作收件箱 API

### 3.1 收件项

| 能力 | Method | Path | 权限编码 | 最低角色 | 说明 |
|------|--------|------|----------|----------|------|
| 收件项列表 | GET | `/api/v1/inbox/items` | `inbox:view` | PROJECT_MEMBER | 收件箱列表 |
| 收件项详情 | GET | `/api/v1/inbox/items/{itemId}` | `inbox:view` | PROJECT_MEMBER | 抽屉详情 |
| 批量标记已读 | POST | `/api/v1/inbox/items/read` | `inbox:update` | PROJECT_MEMBER | 批量处理 |
| 批量认领 | POST | `/api/v1/inbox/items/claim` | `inbox:update` | PROJECT_MEMBER | 批量处理 |
| 批量归档 | POST | `/api/v1/inbox/items/archive` | `inbox:update` | PROJECT_MEMBER | 批量处理 |

### 3.2 审批

| 能力 | Method | Path | 权限编码 | 最低角色 | 说明 |
|------|--------|------|----------|----------|------|
| 审批队列 | GET | `/api/v1/inbox/approvals` | `approval:view` | PROJECT_MEMBER | 审批列表 |
| 审批通过 | POST | `/api/v1/inbox/approvals/{approvalId}/approve` | `approval:approve` | PROJECT_ADMIN | 审批动作（需 confirmToken） |
| 审批拒绝 | POST | `/api/v1/inbox/approvals/{approvalId}/reject` | `approval:approve` | PROJECT_ADMIN | 审批动作（需 confirmToken） |
| 审批转交 | POST | `/api/v1/inbox/approvals/{approvalId}/reassign` | `approval:approve` | PROJECT_ADMIN | 审批转交 |

## 4. 查询参数与响应规格

### 4.1 收件列表查询参数

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `page` | number | 否 | 页码（默认 1） |
| `pageSize` | number | 否 | 每页数量（默认 20，最大 100） |
| `type` | string | 否 | 枚举：`TASK` / `APPROVAL` / `MENTION` / `CHANGE` / `NOTIFICATION` |
| `status` | string | 否 | 枚举：`PENDING` / `PROCESSING` / `DONE` / `ARCHIVED` |
| `priority` | string | 否 | 枚举：`LOW` / `MEDIUM` / `HIGH` / `CRITICAL` |
| `assignee` | string | 否 | `me` 或用户 ID |

### 4.2 收件项响应字段

```json
{
  "id": "number",
  "type": "string",
  "title": "string",
  "status": "string",
  "priority": "string",
  "dueAt": "datetime",
  "entityType": "string",
  "entityId": "number",
  "entityUrl": "string",
  "traceId": "string",
  "read": "boolean",
  "assigneeId": "number",
  "createdAt": "datetime",
  "updatedAt": "datetime"
}
```

### 4.3 审计日志查询参数

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| `actor` | number | 否 | 操作人用户 ID |
| `resourceType` | string | 否 | 资源类型（project / task / document / policy / role 等） |
| `resourceId` | number | 否 | 资源 ID |
| `action` | string | 否 | 操作类型（CREATE / UPDATE / DELETE / APPROVE / REJECT 等） |
| `startTime` | datetime | 否 | 开始时间（ISO 8601） |
| `endTime` | datetime | 否 | 结束时间（ISO 8601） |
| `page` | number | 否 | 页码 |
| `pageSize` | number | 否 | 每页数量 |

### 4.4 审计日志详情响应字段

```json
{
  "id": "number",
  "traceId": "string",
  "actorId": "number",
  "actorName": "string",
  "resourceType": "string",
  "resourceId": "number",
  "action": "string",
  "beforeSnapshot": "object | null",
  "afterSnapshot": "object | null",
  "sourceModule": "string",
  "resultStatus": "string",
  "createdAt": "datetime"
}
```

## 5. 错误码

本模块使用后端统一数字编码体系（参见 `错误码规范.md`）。

| 错误码 | HTTP 状态 | 场景 | 说明 |
|--------|-----------|------|------|
| 20001 | 401 | 未登录 | 需要登录才能访问 |
| 20004 | 403 | 权限不足 | 用户无此操作权限 |
| 30001 | 400 | 参数校验失败 | 请求参数不符合要求 |
| 30002 | 404 | 资源不存在 | 收件项/审批/策略/审计记录不存在 |
| 30004 | 409 | 状态冲突 | 审批已处理、策略状态不允许操作 |
| 30005 | 400 | 业务规则违反 | 策略校验失败、confirmToken 无效 |
| 40001 | 500 | 资源创建失败 | 创建策略/审批记录失败 |
| 40002 | 500 | 资源更新失败 | 更新权限/策略失败 |

> **前端映射说明**：前端原始清单使用语义编码（SYS-0401 -> 20001, SYS-0403 -> 20004, POL-4001 -> 30005, APP-4091 -> 30004, INB-4041 -> 30002），后端统一使用上表数字编码。

## 6. 高风险操作确认机制

以下接口必须在请求体中携带 `confirmToken`，由后端签发、一次性消费：

| 接口 | 需确认原因 |
|------|-----------|
| `PUT /api/v1/admin/roles/{roleId}/permissions` | 权限矩阵变更影响范围广 |
| `POST /api/v1/inbox/approvals/{approvalId}/approve` | 审批决策不可逆 |
| `POST /api/v1/inbox/approvals/{approvalId}/reject` | 审批决策不可逆 |

confirmToken 获取方式：`POST /api/v1/admin/confirm-token`（需与目标操作同权限）。

## 7. 实施状态（截至 2026-05-22）

### 7.1 前端已落地

- API Client：`src/api/modules/system.ts`、`src/api/modules/inbox.ts`
- Store 模块：`src/stores/modules/system.ts`、`src/stores/modules/inbox.ts`
- 路由权限守卫：已校验（无权限到 `/admin/*` 跳转 403）
- 审批动作：已校验高风险二次确认字段 `confirmToken`
- 自动化验证：Store 单测 + E2E 通过

### 7.2 后端待实现

| 优先级 | 接口 | 状态 |
|--------|------|------|
| P0 | `GET /api/v1/admin/roles` | 待实现 |
| P0 | `GET /api/v1/admin/roles/{roleId}/permissions` | 待实现 |
| P0 | `PUT /api/v1/admin/roles/{roleId}/permissions` | 待实现 |
| P0 | `GET /api/v1/admin/audit-logs` | 待实现 |
| P0 | `GET /api/v1/admin/audit-logs/{logId}` | 待实现 |
| P0 | `GET /api/v1/inbox/items` | 待实现 |
| P0 | `GET /api/v1/inbox/items/{itemId}` | 待实现 |
| P0 | `POST /api/v1/inbox/items/read` | 待实现 |
| P0 | `POST /api/v1/inbox/items/claim` | 待实现 |
| P0 | `POST /api/v1/inbox/items/archive` | 待实现 |
| P0 | `GET /api/v1/inbox/approvals` | 待实现 |
| P0 | `POST /api/v1/inbox/approvals/{approvalId}/approve` | 待实现 |
| P0 | `POST /api/v1/inbox/approvals/{approvalId}/reject` | 待实现 |
| P0 | `POST /api/v1/inbox/approvals/{approvalId}/reassign` | 待实现 |
| P1 | `GET /api/v1/admin/organizations/{orgId}/members` | 待实现 |
| P1 | `PATCH /api/v1/admin/organizations/{orgId}/members/{userId}/status` | 待实现 |
| P1 | `PATCH /api/v1/admin/organizations/{orgId}/members/{userId}/role` | 待实现 |
| P1 | `GET /api/v1/admin/policies` | 待实现 |
| P1 | `POST /api/v1/admin/policies` | 待实现 |
| P1 | `PUT /api/v1/admin/policies/{policyId}` | 待实现 |
| P1 | `PATCH /api/v1/admin/policies/{policyId}/status` | 待实现 |

---

最后更新：2026-05-24
