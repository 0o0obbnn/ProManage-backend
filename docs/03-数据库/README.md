---
kind: 参考
status: 当前
updated: 2026-06-18
role: entrypoint
authority: backend
---

# 03-数据库文档入口

| 文档 | role | 用途 |
|---|---|---|
| [数据库表设计.md](./数据库表设计.md) | canonical | 人工可读表模型和维护边界 |
| [数据库迁移指南.md](./数据库迁移指南.md) | canonical | Flyway 执行、验证和回滚 |
| [数据治理与审计.md](./数据治理与审计.md) | canonical | 分级、审计、脱敏和生命周期 |
| [ER模型.md](./ER模型.md) | appendix | 实体关系和字段视图 |
| [初始化SQL.md](./初始化SQL.md) | appendix | 初始化 SQL 参考 |

实际 schema 演进以 `promanage-service/src/main/resources/db/migration/` 为准。
