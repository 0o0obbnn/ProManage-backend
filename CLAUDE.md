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
- `resources/db/migration/` — Flyway 迁移脚本（`V1.0.N__description.sql`）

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

迁移文件放在 `promanage-service/src/main/resources/db/migration/`，命名格式 `V1.0.{N}__{description}.sql`。当前最新版本号通过 `ls` 该目录确认。开发环境 H2 兼容大部分 PostgreSQL 语法，但需注意 `ON UPDATE CURRENT_TIMESTAMP` 等 MySQL 特有语法不适用。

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

<!-- gitnexus:start -->
# GitNexus — Code Intelligence

This project is indexed by GitNexus as **promanage-backend** (17416 symbols, 35779 relationships, 300 execution flows). Use the GitNexus MCP tools to understand code, assess impact, and navigate safely.

> If any GitNexus tool warns the index is stale, run `npx gitnexus analyze` in terminal first.

## Always Do

- **MUST run impact analysis before editing any symbol.** Before modifying a function, class, or method, run `gitnexus_impact({target: "symbolName", direction: "upstream"})` and report the blast radius (direct callers, affected processes, risk level) to the user.
- **MUST run `gitnexus_detect_changes()` before committing** to verify your changes only affect expected symbols and execution flows.
- **MUST warn the user** if impact analysis returns HIGH or CRITICAL risk before proceeding with edits.
- When exploring unfamiliar code, use `gitnexus_query({query: "concept"})` to find execution flows instead of grepping. It returns process-grouped results ranked by relevance.
- When you need full context on a specific symbol — callers, callees, which execution flows it participates in — use `gitnexus_context({name: "symbolName"})`.

## Never Do

- NEVER edit a function, class, or method without first running `gitnexus_impact` on it.
- NEVER ignore HIGH or CRITICAL risk warnings from impact analysis.
- NEVER rename symbols with find-and-replace — use `gitnexus_rename` which understands the call graph.
- NEVER commit changes without running `gitnexus_detect_changes()` to check affected scope.

## Resources

| Resource | Use for |
|----------|---------|
| `gitnexus://repo/promanage-backend/context` | Codebase overview, check index freshness |
| `gitnexus://repo/promanage-backend/clusters` | All functional areas |
| `gitnexus://repo/promanage-backend/processes` | All execution flows |
| `gitnexus://repo/promanage-backend/process/{name}` | Step-by-step execution trace |

## CLI

| Task | Read this skill file |
|------|---------------------|
| Understand architecture / "How does X work?" | `.claude/skills/gitnexus/gitnexus-exploring/SKILL.md` |
| Blast radius / "What breaks if I change X?" | `.claude/skills/gitnexus/gitnexus-impact-analysis/SKILL.md` |
| Trace bugs / "Why is X failing?" | `.claude/skills/gitnexus/gitnexus-debugging/SKILL.md` |
| Rename / extract / split / refactor | `.claude/skills/gitnexus/gitnexus-refactoring/SKILL.md` |
| Tools, resources, schema reference | `.claude/skills/gitnexus/gitnexus-guide/SKILL.md` |
| Index, status, clean, wiki CLI commands | `.claude/skills/gitnexus/gitnexus-cli/SKILL.md` |

<!-- gitnexus:end -->

<!-- code-review-graph MCP tools -->
## MCP Tools: code-review-graph

**IMPORTANT: This project has a knowledge graph. ALWAYS use the
code-review-graph MCP tools BEFORE using Grep/Glob/Read to explore
the codebase.** The graph is faster, cheaper (fewer tokens), and gives
you structural context (callers, dependents, test coverage) that file
scanning cannot.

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
| `detect_changes` | Reviewing code changes — gives risk-scored analysis |
| `get_review_context` | Need source snippets for review — token-efficient |
| `get_impact_radius` | Understanding blast radius of a change |
| `get_affected_flows` | Finding which execution paths are impacted |
| `query_graph` | Tracing callers, callees, imports, tests, dependencies |
| `semantic_search_nodes` | Finding functions/classes by name or keyword |
| `get_architecture_overview` | Understanding high-level codebase structure |
| `refactor_tool` | Planning renames, finding dead code |

### Workflow

1. The graph auto-updates on file changes (via hooks).
2. Use `detect_changes` for code review.
3. Use `get_affected_flows` to understand impact.
4. Use `query_graph` pattern="tests_for" to check coverage.
