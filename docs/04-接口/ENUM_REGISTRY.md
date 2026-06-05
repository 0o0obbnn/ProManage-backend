---
kind: 参考
status: 当前
updated: 2026-05-26
---

# 统一枚举注册表 (Enum Registry)

本文档是 ProManage 系统枚举值的单一事实来源（Single Source of Truth, SoT）。前后端和数据库必须严格遵守此约定。

## 编码规范

- **数据库存储**：`Integer` (如 `0`, `1`, `2`)
- **API 契约 (JSON)**：`String` (UPPER_SNAKE_CASE，如 `"ACTIVE"`, `"IN_PROGRESS"`)
- **前端常量**：TypeScript Enum (String 类型)

---

## 核心领域枚举

### ProjectStatus (项目状态)
| API Value (String) | DB Code (Integer) | 描述 |
| :--- | :--- | :--- |
| `PLANNING` | `0` | 规划中 |
| `ACTIVE` | `1` | 进行中 |
| `COMPLETED` | `2` | 已完成 |
| `ARCHIVED` | `3` | 已归档 |
| `SUSPENDED` | `4` | 已暂停 |

### TaskStatus (任务状态)
| API Value (String) | DB Code (Integer) | 描述 |
| :--- | :--- | :--- |
| `TODO` | `0` | 待办 |
| `IN_PROGRESS` | `1` | 进行中 |
| `TESTING` | `2` | 测试/审核中 |
| `DONE` | `3` | 已完成 |
| `CANCELLED` | `4` | 已取消 |
| `BLOCKED` | `5` | 已阻塞 |
| `CLOSED` | `6` | 已关闭 |

### Priority (通用优先级)
> 适用于 Project, Task, Document, TestCase 等

| API Value (String) | DB Code (Integer) | 描述 |
| :--- | :--- | :--- |
| `LOW` | `1` | 低 |
| `MEDIUM` | `2` | 中 |
| `HIGH` | `3` | 高 |
| `URGENT` | `4` | 紧急 |

### DocumentStatus (文档状态)
| API Value (String) | DB Code (Integer) | 描述 |
| :--- | :--- | :--- |
| `DRAFT` | `0` | 草稿 |
| `UNDER_REVIEW` | `1` | 审核中 |
| `PUBLISHED` | `2` | 已发布 |
| `ARCHIVED` | `3` | 已归档 |
| `APPROVED` | `4` | 已批准 |
| `DEPRECATED` | `5` | 已废弃 |

### ChangeRequestStatus (变更请求状态)
> 注：由于历史原因，变更请求在 DB 中可能以 String 存储。

| API Value (String) | DB Value (String) | 描述 |
| :--- | :--- | :--- |
| `DRAFT` | `DRAFT` | 草稿 |
| `SUBMITTED` | `SUBMITTED` | 已提交 |
| `UNDER_REVIEW` | `UNDER_REVIEW` | 审核中 |
| `APPROVED` | `APPROVED` | 已批准 |
| `REJECTED` | `REJECTED` | 已拒绝 |
| `IMPLEMENTED` | `IMPLEMENTED` | 已实施 |
| `CLOSED` | `CLOSED` | 已关闭 |
| `CANCELLED` | `CANCELLED` | 已取消 |

### TestCaseStatus (测试用例状态)
| API Value (String) | DB Code (Integer) | 描述 |
| :--- | :--- | :--- |
| `DRAFT` | `0` | 草稿 |
| `READY` | `1` | 待执行 |
| `IN_PROGRESS` | `2` | 执行中 |
| `PASSED` | `3` | 已通过 |
| `FAILED` | `4` | 已失败 |
| `BLOCKED` | `5` | 阻塞中 |
| `SKIPPED` | `6` | 已跳过 |

### TestCaseType (测试用例类型)
> 通常作为 String 存储

| API Value (String) | 描述 |
| :--- | :--- |
| `FUNCTIONAL` | 功能测试 |
| `PERFORMANCE` | 性能测试 |
| `SECURITY` | 安全测试 |
| `UI` | UI 测试 |
| `INTEGRATION` | 集成测试 |
| `REGRESSION` | 回归测试 |
| `ACCEPTANCE` | 验收测试 |
| `UNIT` | 单元测试 |
