# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## 语言要求

- 始终使用中文回复用户消息
- 代码中的注释使用中文
- 非代码的产出物（文档、报告、计划等）均使用中文
- 变量名、方法名、类名等标识符保持英文（遵循 Java 命名规范）
- Git 提交信息使用英文（遵循 conventional commits 格式）

## 常用命令

```bash
# 编译（静默模式）
mvn compile -q

# 运行全部测试
mvn test

# 运行单个测试类
mvn test -Dtest=AuthControllerTest -pl promanage-api

# 运行单个测试方法
mvn test -Dtest="AuthControllerTest#login_success" -pl promanage-api

# 仅编译不测试
mvn compile -q

# 启动应用（开发环境，H2 内存数据库）
mvn spring-boot:run -pl promanage-api

# 跳过测试打包
mvn package -DskipTests -pl promanage-api
```

应用启动后端口：`8080`，H2 控制台：`/h2-console`（开发环境）

## 架构概览

Spring Boot 3.5.6 + Java 21 多模块项目，依赖注入方式为构造器注入（`@RequiredArgsConstructor`）。

### 模块依赖关系（从底层到上层）

```
promanage-common          # 通用工具：Result<T>、ResultCode、User 实体、异常体系
    ↑
promanage-dto             # 早期 DTO（Organization/Project 相关），部分已迁移到 service 模块
    ↑
promanage-infrastructure  # 横切关注点：Spring Security、JWT 过滤器、CORS、租户隔离、缓存配置
    ↑
promanage-service         # 核心业务：实体、Mapper、Service 实现、数据库迁移（Flyway）
    ↑
promanage-api             # REST 层：Controller、API 级 DTO、启动入口 ProManageApplication
```

### promanage-service 内部包结构

- `entity/` — MyBatis-Plus 实体，表名用 `@TableName("tb_xxx")` 映射，字段用 `@TableField`
- `mapper/` — MyBatis-Plus Mapper 接口，继承 `BaseMapper<T>`
- `service/` — Service 接口（`IXxxService`）
- `impl/` — Service 实现（`XxxServiceImpl`）
- `dto/request/`、`dto/response/` — 业务 DTO
- `search/` — 搜索抽象层（`SearchBackend` 接口 → `DatabaseSearchBackend` / `ElasticsearchSearchBackend`）
- `notification/` — 通知投递渠道（`NotificationDeliveryChannel` 接口）
- `preview/` — 文档预览渲染器链（`DocumentPreviewRenderer`）
- `infrastructure/minio/` — MinIO 文件存储服务
- `resources/db/migration/` — Flyway 迁移脚本（`V2.0.N__description.sql`，当前最新 V2.0.9）

### promanage-api 内部包结构

- `controller/` — REST Controller，统一返回 `Result<T>`（来自 promanage-common）
- `dto/response/` — API 响应 DTO（使用 `@Builder` + `@JsonProperty`）
- `config/` — Spring 配置类（Security、WebSocket、CORS 等）

## 关键约定

### 统一响应格式
所有 Controller 返回 `Result<T>`，业务异常抛出 `BusinessException(ResultCode, message)`。

### 权限校验
Controller 使用 `@PreAuthorize` + SpEL 表达式调用 `PermissionServiceImpl` 的方法：
- `@permissionService.isProjectMember(authentication.principal.id, #projectId)`
- `@permissionService.canAccessDocument(authentication.principal.id, #documentId)`
- `hasRole('ADMIN')`

Service 层获取当前用户：`SecurityUtils.getCurrentUserId().orElseThrow(...)`

### 数据库
- 开发环境用 H2（PostgreSQL 兼容模式），生产环境用 PostgreSQL
- 逻辑删除：`deleted` 字段，MyBatis-Plus 全局配置 `logic-delete-field: deleted`
- 主键策略：`id-type: auto`
- 表名前缀：`tb_`（部分表如 `tags` 例外）

### 缓存
Spring Cache + Caffeine，Service 层使用 `@Cacheable` / `@CacheEvict`，缓存名如 `"documents"`、`"documentVersions"`。

### 文件存储
MinIO 可选，通过 `minio.enabled` 配置开关。禁用时回退到占位符 URL。

## 数据库迁移规范

迁移文件放在 `promanage-service/src/main/resources/db/migration/`，命名格式 `V2.0.{N}__{description}.sql`（当前最新 V2.0.9；新脚本从 V2.0.10 起顺延，实际以 `ls` 该目录为准）。开发环境 H2 兼容大部分 PostgreSQL 语法，但需注意：`ON UPDATE CURRENT_TIMESTAMP`（MySQL 专有）、`::regclass` 类型转换、`jsonb` 类型、`public.` schema 前缀等 H2 不支持，新脚本须避免（见 known-issues #21）。

## 治理版承重墙规范（ADR 0003-0008，必须遵守）

> 本项目处于「治理版」开发期。以下 6 条架构决策为强制规范，**写任何新代码前必须遵守**，违反即返工。
> 完整文档：`docs/current/02-architecture/治理版架构设计.md` 与 `docs/current/02-architecture/adr/0003`~`0008`。
> 完成度定义：真实数据持久化 + 前后端契约打通 + 操作级权限管控，三者缺一不算完成。禁止返回 mock/硬编码数据。

### ADR 0003 — 领域模块化单体（Spring Modulith）
- 后端按 bounded context 分模块：`iam / project / task / document / change / test / notification / search / platform`。
- 跨模块**只能**通过应用服务接口或领域事件通信，**禁止**跨模块直接访问对方 entity/mapper。
- `ApplicationModules.verify()` 架构测试是 CI 门禁，改动不得破坏模块边界。

### ADR 0004 — API 契约（RFC 9457 + 标准分页 + 幂等键）
- 错误响应用 `application/problem+json`（RFC 9457）+ 正确 HTTP 状态码，**不再**用 `Result<T>` 包错误。
- 成功响应数据直返；分页统一 `{items,page,size,total}`。
- 非幂等写操作支持 `Idempotency-Key` 头。
- 枚举：DB 存 Integer，**API 层一律 String**（UPPER_SNAKE），禁止暴露整数码。详见 `docs/current/04-api/ENUM_REGISTRY.md`。

### ADR 0005 — 事件驱动 + Transactional Outbox
- 领域状态变更发布领域事件，与业务**同事务**写 `tb_event_outbox`。
- 通知/审计/活动时间线等副作用走事件消费者，**不**在业务 service 里直接调用。
- 消费者必须幂等。

### ADR 0006 — 异步作业框架
- 长任务（批量/导入导出/未来测试执行、AI）走作业模式：`202 Accepted + /api/v1/jobs/{id}`，状态机 `PENDING→RUNNING→SUCCEEDED|FAILED|CANCELLED`。
- 禁止用同步 HTTP 承载长任务。

### ADR 0007 — 多租户隔离
- 所有租户级表必须含 `organization_id`，查询/写入强制租户过滤。
- 跨租户隔离测试是 CI 强制用例。默认拒绝跨租户访问（仅 SUPER_ADMIN 特定场景例外）。

### ADR 0008 — 可插拔执行引擎 SPI（治理版仅预留）
- 测试域表预留字段：`engine_type / source / review_status / result_json / artifact_ref`。
- 治理版只定义 `TestExecutionEngine` 接口，不接引擎。

### 权限落地（P0-4）
- 受保护端点用 `@PreAuthorize("hasAuthority('resource:action')")`，权限码取自 `docs/current/04-api/权限码注册表.md`。
- 涉及具体资源的端点叠加 `permissionService` 的 ABAC 归属校验。
- 新端点必须先在权限码注册表登记，再写代码。

### Agent 工作流（每个任务）
1. 先读对应任务卡（`docs/current/08-progress/任务卡-*.md`）+ 相关 module-spec + 本节规范。
2. 改动遵守上述 6 条承重墙。
3. 写真测试（有断言、能因行为变化失败），不写只调用不断言的假测试。
4. 自验：跑任务卡指定的验证命令（编译/测试/grep/架构测试）。
5. 完成度按「真数据+契约通+权限」三条自检，不达标不算完成。

## 工作准则

### 先想再写
- 写代码前先声明假设。不确定就问，不要猜
- 遇到歧义时呈现多种理解，由用户决定方向
- 发现更简单的方案时主动反驳当前方案

### 先读后写
- 添加代码前先读导出接口、调用方、共享工具类
- 不确定代码为何这样组织时，先问再改
- "看起来正交"是最危险的假设

### 定义成功标准
- 每个任务先定义完成条件，循环迭代直到验证通过
- 不要只跟随步骤——理解目标，用目标驱动执行

### 冲突二选一
- 代码风格冲突时（如构造器注入 vs `@Autowired`、缩进不一致），选择更新或更广泛使用的那种
- 解释选择原因，标记另一种待清理
- 不要混合两种冲突的模式

### 测试验证意图
- 测试必须编码"为什么这个行为重要"，不仅是"做了什么"
- 业务逻辑变化时测试必须能失败，否则测试是错的

<!-- code-review-graph MCP tools -->
## MCP Tools: code-review-graph

**IMPORTANT: This project has a knowledge graph. Use
`get_minimal_context` first, then the relevant code-review-graph MCP
tools BEFORE using Grep/Glob/Read to explore the codebase.** The graph
is faster, cheaper (fewer tokens), and gives you structural context
(callers, dependents, test coverage) that file scanning cannot.

### When to use graph tools FIRST

- **Exploring code**: `semantic_search_nodes` or `query_graph` instead of Grep
- **Understanding impact**: `get_impact_radius` instead of manually tracing imports
- **Code review**: `detect_changes` + `get_review_context` instead of reading entire files
- **Finding relationships**: `query_graph` with callers_of/callees_of/imports_of/tests_for
- **Architecture questions**: `get_architecture_overview` + `list_communities`

Fall back to Grep/Glob/Read **only** when the graph doesn't cover what you need.

### Key Tools

| Tool | Use when |
| ------ | ---------- |
| `get_minimal_context` | Starting any graph-assisted task — compact repo and risk context |
| `detect_changes` | Reviewing code changes — gives risk-scored analysis |
| `get_review_context` | Need source snippets for review — token-efficient |
| `get_impact_radius` | Understanding blast radius of a change |
| `get_affected_flows` | Finding which execution paths are impacted |
| `query_graph` | Tracing callers, callees, imports, tests, dependencies |
| `semantic_search_nodes` | Finding functions/classes by name or keyword |
| `get_architecture_overview` | Understanding high-level codebase structure |
| `refactor_tool` | Planning renames, finding dead code |

### Workflow

1. Start with `get_minimal_context` for compact graph status and next-tool suggestions.
2. The graph auto-updates on file changes (via hooks).
3. Use `detect_changes` for code review.
4. Use `get_affected_flows` to understand impact.
5. Use `query_graph` pattern="tests_for" to check coverage.
