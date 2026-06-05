---
title: "ProManage Backend Docs"
category: "指南"
scope: "shared"
type: "guide"
lifecycle: "active"
authority: "shared"
---
# ProManage Backend Docs

## 项目开发文档目录

本文档目录按照软件开发标准流程组织，涵盖从产品定义到代码实现的完整生命周期。

前后端文档颗粒度对齐说明见 [DOCUMENTATION_GRANULARITY_ALIGNMENT.md](./DOCUMENTATION_GRANULARITY_ALIGNMENT.md)。

---

## 文档结构

### 00-product 产品层

| 文档 | 说明 |
|------|------|
| [产品愿景.md](./00-product/产品愿景.md) | 产品愿景、战略目标、竞争优势 |
| [竞品分析.md](./00-product/竞品分析.md) | 竞品对比、市场分析、差异化机会 |
| [用户画像.md](./00-product/用户画像.md) | 核心用户角色、用户旅程地图 |
| [北极星指标.md](./00-product/北极星指标.md) | 核心指标体系、数据埋点规范 |

### 01-requirements 需求层

| 文档 | 说明 |
|------|------|
| [PRD-智能项目管理系统.md](./01-requirements/PRD-智能项目管理系统.md) | 完整产品需求文档 |
| [用户角色与权限矩阵.md](./01-requirements/用户角色与权限矩阵.md) | 角色定义、权限配置 |
| [业务流程图.md](./01-requirements/业务流程图.md) | 核心业务流程、时序图 |
| [页面清单.md](./01-requirements/页面清单.md) | 页面结构、路由规划 |
| [验收标准.md](./01-requirements/验收标准.md) | 功能验收、性能指标、安全要求 |
| [PRD-系统管理台与协作收件箱.md](./01-requirements/PRD-系统管理台与协作收件箱.md) | 系统管理台与协作收件箱产品需求文档 |

### 02-architecture 架构层

| 文档 | 说明 |
|------|------|
| [总体技术架构.md](./02-architecture/总体技术架构.md) | 系统架构图、技术选型 |
| [前端架构.md](./02-architecture/前端架构.md) | 前端技术栈、组件设计 |
| [后端架构.md](./02-architecture/后端架构.md) | 后端架构、分层设计 |
| [AI-Agent架构.md](./02-architecture/AI-Agent架构.md) | AI功能设计、推荐引擎 |
| [部署架构.md](./02-architecture/部署架构.md) | 部署方案、运维配置 |
| [安全合规设计.md](./02-architecture/安全合规设计.md) | 安全设计、审计日志 |
| [代码现状梳理.md](./02-architecture/代码现状梳理.md) | **代码实证现状快照**（全栈）：实际分层/域模型/状态机、设计-实现偏差、风险发现 |

### 03-database 数据库层

| 文档 | 说明 |
|------|------|
| [数据库表设计.md](./03-database/数据库表设计.md) | 数据库表结构摘要 |
| [数据库迁移指南.md](./03-database/数据库迁移指南.md) | 迁移执行指南、回滚方案 |
| [初始化SQL.md](./03-database/初始化SQL.md) | 迁移速查参考 |

### 04-api 接口层

| 文档 | 说明 |
|------|------|
| [openapi.yaml](./04-api/openapi.yaml) | OpenAPI 3.0规范文件 |
| [错误码规范.md](./04-api/错误码规范.md) | API错误码定义 |
| [接口权限说明.md](./04-api/接口权限说明.md) | 接口权限矩阵、认证说明 |
| [API清单-系统管理台与协作收件箱.md](./04-api/API清单-系统管理台与协作收件箱.md) | 系统管理台与协作收件箱接口清单 |

### 05-design 设计层

| 文档 | 说明 |
|------|------|
| [原型说明.md](./05-design/原型说明.md) | UI原型、页面布局 |
| [页面交互规则.md](./05-design/页面交互规则.md) | 交互规范、状态反馈 |
| [UI组件规范.md](./05-design/UI组件规范.md) | 组件样式、设计系统 |

### 06-test 测试层

| 文档 | 说明 |
|------|------|
| [测试策略.md](./06-test/测试策略.md) | 测试策略、测试覆盖 |
| [测试用例.md](./06-test/测试用例.md) | 测试用例、Service测试 |
| [验收测试清单.md](./06-test/验收测试清单.md) | 验收测试清单 |

### 07-codex 开发规范层

| 文档 | 说明 |
|------|------|
| [AGENTS.md](./07-codex/AGENTS.md) | AI Agent协作规范 |
| [PLANS.md](./07-codex/PLANS.md) | 开发计划索引 |
| [TASKS.md](./07-codex/TASKS.md) | 任务管理索引 |
| [开发规范.md](./07-codex/开发规范.md) | 工程规范、代码风格 |

---

## 历史归档

| 目录 | 说明 |
|------|------|
| `archive/tasks/` | 历史任务报告（按backend/frontend/integration分类） |
| `archive/reference/` | 参考文档（架构、PRD） |
| `archive/legacy/` | 旧项目导入文档 |

---

## 快速导航

| 场景 | 文档 |
|------|------|
| 新手入门 | [GETTING_STARTED.md](./guides/GETTING_STARTED.md) |
| 最新开发计划 | [plans/NEXT_DEVELOPMENT_PLAN_*.md](./plans/) |
| 下一版本 AI 项目管理平台任务 | [plans/NEXT_VERSION_AI_AGENT_PM_PLATFORM_TASKS_2026-05-17.md](./plans/NEXT_VERSION_AI_AGENT_PM_PLATFORM_TASKS_2026-05-17.md) |
| PRD实现状态 | [reviews/PRD_IMPLEMENTATION_AUDIT_*.md](./reviews/) |
| 安全·越权审查 | [reviews/安全-越权扫描.md](./reviews/安全-越权扫描.md) |
| 部署指南 | [deployment/](./deployment/) |
| API文档 | [04-api/openapi.yaml](./04-api/openapi.yaml) |

---
最后更新: 2026-06-04
