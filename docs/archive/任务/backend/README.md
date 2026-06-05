---
title: "Database Documentation"
category: "任务"
scope: "backend"
type: "implementation-note"
lifecycle: "archived"
authority: "backend"
---
# Database Documentation

数据库文档已归入 `docs/backend/database/`，作为后端文档的一部分使用。

当前建议按下面顺序阅读：

1. `database_design_documentation.md`
   了解整体表结构、实体关系和设计原则。

2. `database_setup_guide.md`
   了解开发/测试环境初始化思路和依赖准备方式。

3. `production_database_config.md`
   了解生产环境下的高可用、安全和性能配置建议。

4. `COMPLETE_DATABASE_INIT.sql` / `INIT_DATABASE_COMPLETE.sql`
   作为数据库初始化脚本参考。

5. `FLYWAY_MIGRATIONS_README.md`
   了解历史迁移脚本的职责和命名约定。

6. `ProManage_Elasticsearch_Schema.json`
   作为搜索索引映射参考。

说明：

- 历史性的 SQL 执行说明、一次性初始化说明和带环境残留的信息，已移出当前主入口。
- 如需追溯旧迁移流程或旧环境记录，请查看 `docs/archive/`。
