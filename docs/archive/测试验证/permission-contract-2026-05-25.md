---
kind: 参考
status: 已废弃
updated: 2026-05-25
---

# ProManage 权限码契约映射（2026-05-25）

## 1. 目标
- 统一前端路由权限码与后端 `@PreAuthorize` 校验语义。
- 联调期采用兼容策略：新旧权限码并存，优先保障真实链路可用。

## 2. 映射规则
| 场景 | 前端历史权限码 | 后端主权限码 | 联调兼容策略 |
|---|---|---|---|
| 项目列表/详情 | `project:view` | `project:read` | 前端路由保留 `project:view`，新增 `project:read`；后端 `hasAnyAuthority('project:read','project:view')` |
| 变更列表 | `change:view` | `change:list` | 前端路由保留 `change:view`，新增 `change:list`；后端 `hasAnyAuthority('change:list','change:view')` |
| 测试列表 | `test:view` | `testcase:list` | 前端路由保留 `test:view`，新增 `testcase:list`；后端 `hasAnyAuthority('testcase:list','test:view')` |
| 组织查看 | `org:view` | `ORGANIZATION_VIEW` | 前端路由保留 `org:view`，新增 `ORGANIZATION_VIEW`；后端 `hasAnyAuthority('ORGANIZATION_VIEW','org:view')` |
| 系统管理台入口 | `system:view` | `ORGANIZATION_VIEW`（当前可用控制面能力） | 前端入口改为 `['ORGANIZATION_VIEW','system:view']` 过渡 |

## 3. 本轮落地改动
- 前端：`/Users/liuyibin/project/promanage-frontend/src/router/index.ts`
- 后端：
  - `/Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/ProjectController.java`
  - `/Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/ChangeRequestController.java`
  - `/Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/TestCaseController.java`
  - `/Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/OrganizationController.java`
  - `/Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/LicenseController.java`

## 4. 已知边界
- 本文档仅解决权限码契约不一致问题，不覆盖接口缺失问题。
- `/api/v1/admin/*`、`/api/v1/inbox/*`、`/api/v1/feed`、`/api/v1/workspaces/*` 仍存在路径或实现缺失，需另行修复。

## 5. 后续收敛建议
1. 以 `*:read/list/create/update/delete` 为统一后端规范，逐步废弃 `*:view`。
2. 在后端提供权限码枚举常量，前端从同一来源生成路由权限配置。
3. 在 CI 增加权限契约快照对比检查，防止新增漂移。
