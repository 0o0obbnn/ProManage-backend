---
kind: 参考
status: 当前
updated: 2026-06-18
role: entrypoint
authority: backend
---

# 04-接口文档入口

## 权威顺序

1. [openapi.yaml](./openapi.yaml) — API 路径、参数和响应的机器契约。
2. [错误码规范.md](./错误码规范.md) — 业务错误码。
3. [接口权限说明.md](./接口权限说明.md) — 认证与授权边界。
4. [ENUM_REGISTRY.md](./ENUM_REGISTRY.md) — 跨端枚举。
5. [API版本管理与开放API.md](./API版本管理与开放API.md) — 版本和兼容策略。

Vue 调用与错误处理规范见 `../../../promanage-frontend/docs/04-接口/API集成规范.md`；React 适配以 React 仓库 schemas、adapters 和模块规格为准。

## 维护规则

- Markdown 不复制完整端点清单。
- Controller 新增或修改接口后必须同步 OpenAPI。
- 未进入 OpenAPI 的管理台、策略中心或收件箱端点视为规划缺口，不得按已实现能力对外承诺。
- 标签、评论、关联文档等实现细节应由代码、测试和 OpenAPI 共同证明，时间点 implementation notes 不作为事实源。
