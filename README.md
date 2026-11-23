# ProManage Backend

Spring Boot 3.5 + Java 21 多模块项目，提供项目管理、文档管理、任务管理、变更管理、测试管理等 REST API。

## 技术栈

| 技术 | 版本 | 用途 |
|------|------|------|
| Spring Boot | 3.5.6 | 核心框架 |
| Java | 21 | 开发语言 |
| PostgreSQL | 15+ | 生产数据库（开发环境使用 H2 PostgreSQL 兼容模式） |
| MyBatis-Plus | 3.5.9 | ORM |
| Caffeine | 3.1.8 | 本地缓存 |
| Redis (Redisson) | 3.30.0 | 分布式缓存（可选） |
| Elasticsearch | 8.13.4 | 全文搜索（可选，支持数据库搜索降级） |
| MinIO | 8.5.9 | 文件存储（可选） |
| JWT (jjwt) | 0.12.5 | 认证授权 |
| SpringDoc OpenAPI | 2.8.17 | API 文档 |
| Flyway | 10.12.0 | 数据库迁移 |
| Lombok + MapStruct | — | 代码生成 |

## 模块结构

```
promanage-common          通用工具：Result<T>、ResultCode、User 实体、异常体系
    ↑
promanage-dto             早期 DTO（Organization/Project 相关），部分已迁移到 service 模块
    ↑
promanage-infrastructure  横切关注点：Spring Security、JWT 过滤器、CORS、租户隔离、缓存配置
    ↑
promanage-service         核心业务：实体、Mapper、Service 实现、数据库迁移（Flyway）
    ↑
promanage-api             REST 层：Controller、API 级 DTO、启动入口 ProManageApplication
```

## 快速开始

```bash
# 编译
./mvnw compile -q

# 运行测试
./mvnw test

# 启动（开发环境，H2 内存数据库，端口 8080）
./mvnw spring-boot:run -pl promanage-api

# 打包
./mvnw package -DskipTests -pl promanage-api
```

启动后访问：
- 应用：http://localhost:8080
- Swagger UI：http://localhost:8080/swagger-ui.html
- H2 控制台：http://localhost:8080/h2-console（仅开发环境）

## 数据库

- 开发环境：H2 内存数据库（PostgreSQL 兼容模式），零配置启动
- 生产环境：PostgreSQL 15+
- 迁移脚本：`promanage-service/src/main/resources/db/migration/`，使用 Flyway 管理
- 命名规范：`V2.0.{N}__{description}.sql`

### 核心表（54 张，以 Flyway 迁移为准）

| 业务域 | 主要表 |
|--------|--------|
| 用户权限 | tb_user, tb_role, tb_permission, tb_user_role, tb_role_permission, tb_security_policy |
| 项目管理 | tb_project, tb_project_member, tb_project_activity |
| 任务管理 | tb_task, tb_task_activity, tb_task_attachment, tb_task_check_item, tb_task_comment, tb_task_dependency, tb_task_time_tracking |
| 文档管理 | tb_document, tb_document_version, tb_document_folder, document_tags, tb_document_comment, tb_document_attachment, tb_document_relation, tb_document_access_logs, tb_document_anchor, tb_document_edit_session, tb_document_upload_session |
| 变更管理 | tb_change_request, tb_change_request_approval, tb_change_request_impact |
| 测试管理 | tb_test_case, tb_test_execution |
| 通知协作 | tb_notification, tb_notification_rules, tb_subscription, tb_content_follow |
| 审计运营 | tb_audit_log, tb_user_event, tb_license, tb_usage_snapshot, tags |

### 设计规范

- 表名前缀：`tb_`（部分表如 `tags` 例外）
- 逻辑删除：`deleted` 字段（MyBatis-Plus 全局配置）
- 乐观锁：`version` 字段
- 审计字段：`created_at`、`updated_at`（触发器自动更新）、`creator_id`、`updater_id`

## API 概览

所有 Controller 返回 `Result<T>`，业务异常抛出 `BusinessException(ResultCode, message)`。

启动后访问 Swagger UI 查看完整文档。按业务域分组的主要端点：

| 业务域 | Controller | 端点前缀 |
|--------|-----------|---------|
| 认证 | AuthController | `/api/v1/auth` |
| 用户 | UserController | `/api/v1/users` |
| 项目 | ProjectController | `/api/v1/projects` |
| 任务 | TaskActionController, TaskQueryController, SubTaskController | `/api/v1/tasks` |
| 文档 | DocumentActionController, DocumentQueryController, DocumentVersionController 等 | `/api/v1/documents` |
| 变更 | ChangeRequestController | `/api/v1/change-requests` |
| 测试 | TestCaseController, TestPlanController, BugController | `/api/v1/test-cases` |
| 通知 | NotificationController, NotificationRuleController | `/api/v1/notifications` |
| 收件箱 | InboxController | `/api/v1/inbox` |
| 搜索 | SearchController | `/api/v1/search` |
| 仪表盘 | DashboardController, AnalyticsController | `/api/v1/dashboard` |
| 管理后台 | AdminController, OrganizationAdminController, PolicyController | `/api/v1/admin` |

## 权限体系

Controller 使用 `@PreAuthorize` + SpEL 表达式进行权限校验，Service 层通过 `SecurityUtils.getCurrentUserId()` 获取当前用户。

### 角色

| 角色 | 说明 |
|------|------|
| SUPER_ADMIN | 超级管理员 |
| EXECUTIVE | 高层管理者 |
| PRODUCT_MANAGER | 产品经理 |
| DEVELOPER | 开发人员 |
| QA | 测试人员 |
| EXTERNAL_VENDOR | 外部供应商 |
| EXTERNAL_AUDITOR | 外部审计 |
| EXTERNAL_CUSTOMER | 外部客户 |

## 代码质量

```bash
# Checkstyle 代码风格检查
./mvnw checkstyle:check

# PMD 静态分析
./mvnw pmd:check

# SonarQube 扫描
./mvnw clean verify sonar:sonar

# 测试覆盖率（JaCoCo）
./mvnw clean test jacoco:report
# 报告位置：target/site/jacoco/index.html
```

覆盖率门禁：行覆盖 ≥ 12%，分支覆盖 ≥ 12%（JaCoCo BUNDLE 基线，`pom.xml` 中按分级策略逐步收紧）。

## 关键约定

- **依赖注入**：构造器注入（`@RequiredArgsConstructor`），不使用 `@Autowired`
- **统一响应**：所有 Controller 返回 `Result<T>`
- **缓存**：Spring Cache + Caffeine，Service 层使用 `@Cacheable` / `@CacheEvict`
- **文件存储**：MinIO 可选，通过 `minio.enabled` 配置开关，禁用时回退到占位符 URL
- **搜索**：`SearchBackend` 接口抽象，支持数据库搜索和 Elasticsearch 双后端切换

## 详细架构文档

项目内有完整的 Claude Code 指引文件，包含架构细节和工作准则：
- [`CLAUDE.md`](./CLAUDE.md) — 架构概览、模块结构、关键约定、工作准则
