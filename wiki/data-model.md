# 数据模型与数据库迁移

## 数据库选型与迁移管理

- **开发环境**：默认激活 dev 档案（`application.yml:9`），数据源为 **H2 文件库** `jdbc:h2:file:./data/promanage-dev`（PostgreSQL 兼容模式，`application-dev.yml:5`），schema 由 `spring.sql.init` 加载 `db/h2/dev-auth-bootstrap.sql` 初始化（`application-dev.yml:27-30`）；`application.yml:13` 的 `jdbc:h2:mem:promanage`（内存库）仅是未被 dev 覆盖前的 base 默认值。base 档案下 Flyway 关闭（`application.yml:31-33`）。
- **生产环境**：PostgreSQL 15+，`application-prod.yml` / `application-dev-pg.yml` 档案显式开启 Flyway；仓库根另有 `flyway-prod.conf`。
- **迁移脚本位置**：`promanage-service/src/main/resources/db/migration/`，命名规范 `V2.0.{N}__{description}.sql`（早期为 `V1.0.{N}`，`README.md:57-62`）。
- **规模实测**：该目录现有 **33 个** `.sql` 迁移脚本（`ls *.sql | wc -l` = 33；目录条目共 34 个，多出的一个是 README.md），最新为 `V2.0.32__add_change_request_extension_columns.sql`，其次为 `V2.0.31__align_change_request_schema.sql`（实测 `ls`；CLAUDE.md:104 记载的「当前最新 V2.0.9」已过期，以目录实际为准）。
- **基础设施事件表**：`V2.0.7__create_tb_event_outbox.sql`、`V2.0.8__create_tb_event_consumed.sql`（事件 outbox 与消费去重）、`V2.0.9__create_tb_job.sql`（异步作业）、`V2.0.26__add_organization_id_to_core_tables.sql`（多租户列补齐）。

## 业务域核心表（README.md:64-75）

| 业务域 | 主要表 |
|--------|--------|
| 用户权限 | tb_user, tb_role, tb_permission, tb_user_role, tb_role_permission, tb_security_policy |
| 项目管理 | tb_project, tb_project_member, tb_project_activity |
| 任务管理 | tb_task, tb_task_activity, tb_task_attachment, tb_task_check_item, tb_task_comment, tb_task_dependency, tb_task_time_tracking |
| 文档管理 | tb_document, tb_document_version, tb_document_folder, tb_document_tag, tb_document_comment, tb_document_attachment, tb_document_relation, tb_document_access_log, tb_document_anchor, tb_document_edit_session, tb_document_upload_session, tb_document_favorite |
| 变更管理 | tb_change_request, tb_change_request_approval, tb_change_request_impact |
| 测试管理 | tb_test_case, tb_test_execution |
| 通知协作 | tb_notification, tb_notification_rule, tb_subscription, tb_content_follow, tb_folder_shares |

注：`tb_content_follow` 与 `tb_folder_shares`（实体映射为复数，`FolderShare.java:12` `@TableName("tb_folder_shares")`）不在当前活动迁移目录 `db/migration/` 的任何脚本中创建（活动目录 grep 零命中），仅存在于归档目录 `db/archive/v1-migrations/` 的 `V1.0.12__create_content_follow_table.sql` 与 `V1.0.8__create_folder_shares_table.sql`。
| 审计运营 | tb_audit_log, tb_user_event, tb_license, tb_usage_snapshot, tags |
| 事件/作业 | tb_event_outbox, tb_event_consumed, tb_job（见迁移 V2.0.7-9） |
| AI（新增） | 迁移 `V2.0.28__ai_agent_init.sql` 建立 AI Agent 相关表（实体含 AiFeedback、AiThreadMetadata） |

README 记载「43 个实体」，实测 `promanage-service/.../entity/` 目录现有 **53 个**实体文件且全部带 `@TableName` 注解（`grep -rl "@TableName" | wc -l` = 53），以实测为准。

## 实体层约定（promanage-service/entity）

- 表名映射：`@TableName("tb_xxx")`，字段用 `@TableField`（`CLAUDE.md:61`）。表名前缀 `tb_`，部分表例外（如 `Tag.java:21` 映射 `@TableName("tags")`，`README.md:79`）。
- 公共基类 `BaseEntity`（common 模块 `common/entity/BaseEntity.java`）。
- **逻辑删除**：`deleted` 字段，MyBatis-Plus 全局配置 `logic-delete-field: deleted`（`application.yml:41-45`）。
- **乐观锁**：`version` 字段（`README.md:81`）。
- **审计字段**：`created_at` / `updated_at`（触发器自动更新）、`creator_id` / `updater_id`（`README.md:82`）。
- **主键**：`id-type: auto`（`application.yml:47`）。
- **多租户**：租户级表必须含 `organization_id`，由 `TenantContext` 强制过滤（ADR 0007）。
- **枚举存储**：DB 存 Integer，API 层一律 String（UPPER_SNAKE），禁止暴露整数码（ADR 0004，`CLAUDE.md:121`）。

## H2 / PostgreSQL 兼容注意点

开发用 H2 兼容大部分 PostgreSQL 语法，但以下写法 H2 不支持，新脚本须避免（`CLAUDE.md:104`）：

- `ON UPDATE CURRENT_TIMESTAMP`（MySQL 专有）
- `::regclass` 类型转换
- `jsonb` 类型
- `public.` schema 前缀

## ORM 配置要点（application.yml:36-49）

- `map-underscore-to-camel-case: true`（下划线列名 ↔ 驼峰字段）
- Mapper 扫描：主类 `@MapperScan("com.promanage.service.mapper")`（仅扫带 `@Mapper` 注解接口），XML 位置 `classpath*:mapper/**/*.xml`
- 连接池：HikariCP，最大 20 连接（`application.yml:17-22`）
