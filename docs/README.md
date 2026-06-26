---
kind: 参考
status: 当前
updated: 2026-06-05
---

# ProManage Backend Docs

后端 docs 是 ProManage 产品、需求、数据库、API、后端架构、后端测试和运维部署的主要事实源。前端 docs 只维护前端执行口径、前端架构、UIUX、前端测试和联调说明。

## 当前主文档

| 层级 | 主文档 | 用途 |
|---|---|---|
| 00 产品 | [产品定义与现状.md](./00-产品/产品定义与现状.md) | 产品定位、用户、指标、竞品、现状评估 |
| 01 需求 | [PRD-智能项目管理系统.md](./01-需求/PRD-智能项目管理系统.md) | 全局产品需求 |
| 01 需求 | [用户角色与权限矩阵.md](./01-需求/用户角色与权限矩阵.md) | 角色、权限、业务校验 |
| 01 需求 | [页面清单.md](./01-需求/页面清单.md) | 页面结构和路由规划 |
| 02 架构 | [总体技术架构.md](./02-架构/总体技术架构.md) | 系统架构与技术选型 |
| 02 架构 | [AI能力实现路径.md](./02-架构/AI能力实现路径.md) | 当前启发式能力与 LLM 路线 |
| 02 架构 | [可观测性架构.md](./02-架构/可观测性架构.md) | 指标、日志、追踪、告警 |
| 02 架构 | [开放平台与集成中心.md](./02-架构/开放平台与集成中心.md) | Webhook、Open API、集成生态 |
| 03 数据库 | [数据库表设计.md](./03-数据库/数据库表设计.md) | 数据表设计事实源 |
| 03 数据库 | [ER模型.md](./03-数据库/ER模型.md) | 实体关系和数据字典 |
| 03 数据库 | [数据库迁移指南.md](./03-数据库/数据库迁移指南.md) | 迁移、验证、回滚 |
| 03 数据库 | [数据治理与审计.md](./03-数据库/数据治理与审计.md) | 数据分级、审计、脱敏、生命周期 |
| 04 接口 | [openapi.yaml](./04-接口/openapi.yaml) | OpenAPI 契约事实源 |
| 04 接口 | [错误码规范.md](./04-接口/错误码规范.md) | API 错误码 |
| 04 接口 | [接口权限说明.md](./04-接口/接口权限说明.md) | 接口权限与认证 |
| 04 接口 | [ENUM_REGISTRY.md](./04-接口/ENUM_REGISTRY.md) | 枚举事实源 |
| 05 设计 | [设计权威入口](./05-设计/README.md) | 路由到 Vue 与 React 各自设计事实源 |
| 06 测试 | [测试策略.md](./06-测试/测试策略.md) | 后端测试策略 |
| 06 测试 | [契约与性能测试基线.md](./06-测试/契约与性能测试基线.md) | 契约和性能基线 |
| 07 规范 | [开发规范.md](./07-规范/开发规范.md) | 后端工程规范 |
| 07 规范 | [DOC-CONVENTIONS.md](./07-规范/DOC-CONVENTIONS.md) | 文档元数据和看板规则 |

## 前端执行入口（跨仓）

> 前端 docs 承载 UIUX、前端架构与前端执行口径；后端如需了解页面/交互/组件实现，点击直达。

| 主题 | 前端权威入口 |
|---|---|
| UIUX 设计规范 | [frontend `05-设计/UIUX/UIUX设计规范.md`](../../promanage-frontend/docs/05-设计/UIUX/UIUX设计规范.md) |
| UI 组件 / 交互 / 原型 | [frontend `05-设计/`](../../promanage-frontend/docs/05-设计/) |
| 前端架构与 ADR | [frontend `02-架构/`](../../promanage-frontend/docs/02-架构/) |
| 前端 docs 总览 | [frontend `docs/README.md`](../../promanage-frontend/docs/README.md) |

## 维护规则

1. 同类型当前文档优先整合成主文档，不用索引掩盖内容分散。
2. 当前事实源保留在编号目录；历史计划、报告、截图、证据进入 `archive/`。
3. 产品、需求、数据库、API 的权威内容优先维护在 backend docs。
4. frontend 发现事实源缺失时，先提出待回填项，再同步 backend 文档。
5. 新增当前文档必须带 `kind/status/updated` frontmatter。

## 历史归档

`archive/` 只作为历史证据和旧版本材料，不作为当前事实源。需要恢复历史上下文时再进入对应目录查找。

| 目录 | 内容 |
|---|---|
| `archive/任务/` | 历史任务实施记录 |
| `archive/报告/` | 历史修复、交付、状态报告 |
| `archive/计划/` | 已过期或已执行计划 |
| `archive/评审/` | 历史审查和审计 |
| `archive/测试验证/` | 测试执行与证据 |
| `archive/reference/` | 旧版参考文档 |
| `archive/legacy/` | 旧项目导入文档 |

## 快速入口

| 场景 | 入口 |
|---|---|
| 新手入门 | [07-规范/指南/GETTING_STARTED.md](./07-规范/指南/GETTING_STARTED.md) |
| 部署 | [07-规范/部署/DEPLOYMENT_INDEX.md](./07-规范/部署/DEPLOYMENT_INDEX.md) |
| 运维 | [07-规范/运维/operations-guide.md](./07-规范/运维/operations-guide.md) |
| API 契约 | [04-接口/openapi.yaml](./04-接口/openapi.yaml) |
| 文档规范 | [07-规范/DOC-CONVENTIONS.md](./07-规范/DOC-CONVENTIONS.md) |
