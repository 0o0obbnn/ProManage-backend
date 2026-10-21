# 系统架构

## 整体架构图

```mermaid
flowchart TB
    subgraph Client["客户端"]
        FE["React 前端 / API 调用方"]
    end

    subgraph FilterChain["SecurityFilterChain（SecurityConfig）"]
        SHF["SecurityHeadersFilter<br/>CSP/HSTS 安全响应头"]
        RLF["RateLimitFilter<br/>登录/注册/重置限流"]
        JWT["JwtAuthenticationFilter<br/>Bearer Token 解析认证"]
    end

    subgraph ApiModule["promanage-api"]
        CTRL["39 个 REST Controller<br/>统一返回 Result&lt;T&gt; / RFC 9457 ProblemDetail"]
        WS["WebSocket /ws/notifications"]
    end

    subgraph ServiceModule["promanage-service"]
        SVC["业务 Service（47 个接口 / 59 个实现）"]
        EVT["DomainEventPublisher → OutboxEventWriter<br/>同事务写 tb_event_outbox（ADR 0005）"]
        RELAY["OutboxRelay @Scheduled(5s)<br/>中继投递"]
        CONS["EventConsumer（幂等）<br/>Notification / Audit"]
        JOB["Job 框架：JobHandler SPI<br/>PENDING→RUNNING→终态（ADR 0006）"]
        SRCH["SearchBackend 抽象<br/>Database / Elasticsearch 双后端"]
        NOTI["NotificationDeliveryChannel<br/>Email / Slack / Teams / Webhook"]
    end

    subgraph Infra["promanage-infrastructure"]
        TEN["TenantInterceptor / TenantContext<br/>organization_id 租户过滤（ADR 0007）"]
        CACHE["Caffeine 缓存配置"]
        MINIO["MinIO 文件存储（可选）"]
    end

    subgraph Storage["存储"]
        DB[("H2(dev) / PostgreSQL 15+(prod)")]
        REDIS[("Redis（可选）")]
        ES[("Elasticsearch（可选）")]
    end

    FE --> SHF --> RLF --> JWT --> CTRL
    CTRL --> SVC
    SVC --> TEN
    SVC --> CACHE
    SVC --> EVT --> DB
    RELAY --> CONS --> NOTI
    SVC --> SRCH
    SRCH -.可选.-> ES
    SVC --> MINIO
    SVC --> DB
    CACHE -.可选.-> REDIS
    WS -.推送.-> FE
```

过滤器顺序依据 `SecurityConfig.java:174-180`：`securityHeadersFilter` → `rateLimitFilter` → `jwtAuthenticationFilter`（均 addFilterBefore 于 UsernamePasswordAuthenticationFilter 之前依次叠加）。

## 核心模块职责与交互

依赖链（已从各模块 `pom.xml` 逐一验证）：

```text
promanage-common（Result/ResultCode、BusinessException、User 实体、枚举）
    ↑                ↑
promanage-dto    promanage-infrastructure（Security/JWT/CORS/租户/缓存/MinIO/过滤器）
    ↑                ↑
    └────── promanage-service（实体/Mapper/Service/事件/作业/搜索/Flyway）
                     ↑
                promanage-api（Controller/API DTO/ProManageApplication）
```

- **promanage-api**：REST 门面。39 个 Controller 按 CQRS 风格拆分读写（如 `TaskActionController` / `TaskQueryController`、`DocumentActionController` / `DocumentQueryController`），统一返回 `Result<T>`；异常经 `BusinessException(ResultCode, message)` 语义化抛出（`README.md:84-88`）。
- **promanage-service**：核心业务。MyBatis-Plus 实体（53 个，均带 `@TableName`）+ Mapper + Service 接口/实现；另含三个可插拔抽象——搜索（`search/SearchBackend` → `DatabaseSearchBackend` / `ElasticsearchSearchBackend`）、通知投递（`notification/NotificationDeliveryChannel` → Email/Slack/Teams/Webhook 四渠道）、文档预览（`preview/DocumentPreviewRenderer` 渲染器链：Pdf/Text/Unsupported）（目录清单实测于 `promanage-service/src/main/java/com/promanage/service/`）。
- **promanage-infrastructure**：横切关注点。Spring Security 配置、JWT 生成/校验/黑名单、租户拦截器、缓存与 MinIO 配置。
- **promanage-common**：零业务依赖的公共层，`Result<T>`（`common/domain/Result.java:27`，字段 code/message/data）、`ResultCode`、`BusinessException`、`PageResult`、`ApiResponseWrapper`、公共注解（`@Idempotent`、`@PolicyEnforced`、`@Auditable`）。
- **启动装配**：`ProManageApplication`（`ProManageApplication.java:21-40`）扫描五个包、`@MapperScan("com.promanage.service.mapper")`，开启 Caching/Async/Scheduling/事务管理，并显式排除 Elasticsearch 自动装配（ES 为可选件）。主类置于根包 `com.promanage`，使 Spring Modulith 以其为模块命名空间根（`ProManageApplication.java:13-19`）。

## 关键数据流

**1. 同步请求流**：客户端 →（SecurityHeadersFilter → RateLimitFilter → JwtAuthenticationFilter）→ Controller（`@PreAuthorize` 权限校验 + `permissionService` ABAC 归属校验）→ Service（`SecurityUtils.getCurrentUserId()` 取当前用户、`TenantContext` 强制租户过滤）→ MyBatis-Plus Mapper → 数据库；读路径可命中 Caffeine 缓存（`@Cacheable`）。

**2. 领域事件流（ADR 0005）**：业务 Service 在事务内调用 `DomainEventPublisher.publish(event)`（方法体仅校验事件非 null，`DomainEventPublisher.java:41-48`；注意代码并无事务守卫——「事务外抛 IllegalStateException」只是 javadoc 声明，`DomainEventPublisher.java:36`，事务外发布的真实效果是 `OutboxEventWriter` 的 BEFORE_COMMIT 监听器不触发、事件静默丢失，`OutboxEventWriter.java:37-41`）→ `OutboxEventWriter` 在 BEFORE_COMMIT 阶段与业务**同事务**写 `tb_event_outbox`（业务回滚则事件不入库）→ `OutboxRelay` 定时（默认 5s，`OutboxRelay.java:65`）经 self 代理触发事务投递 → `NotificationEventConsumer` / `AuditEventConsumer` 等消费者幂等消费（借 `tb_event_consumed` 去重）→ 通知经 `NotificationDeliveryChannel` 多渠道外发。通知/审计等副作用不在业务 Service 内直调。

**3. 异步作业流（ADR 0006）**：长任务（批量/导入导出等）不接受同步 HTTP，返回 `202 Accepted + /api/v1/jobs/{id}`；`job/` 包的 `JobHandler` SPI + `JobHandlerRegistry` + `JobService` 驱动状态机 `PENDING→RUNNING→SUCCEEDED|FAILED|CANCELLED`（`JobStatus` 枚举位于 common 模块）。

## 治理版承重墙（ADR 0003-0008，摘自 CLAUDE.md:106-143）

| ADR | 决策 | 要点 |
|-----|------|------|
| 0003 | 领域模块化单体（Spring Modulith） | 按 bounded context 分模块；跨模块只走应用服务接口或领域事件；`ApplicationModules.verify()` 为 CI 门禁 |
| 0004 | API 契约 | 错误用 `application/problem+json`（RFC 9457）+ 正确状态码；分页统一 `{items,page,size,total}`；非幂等写支持 `Idempotency-Key`；枚举 DB 存 Integer、API 层一律 String |
| 0005 | 事件驱动 + Transactional Outbox | 见上文数据流 2；消费者必须幂等 |
| 0006 | 异步作业框架 | 见上文数据流 3；禁止同步 HTTP 承载长任务 |
| 0007 | 多租户隔离 | 租户级表必须含 `organization_id`；查询/写入强制租户过滤；跨租户隔离测试是 CI 强制用例 |
| 0008 | 可插拔执行引擎 SPI | 测试域表预留字段；治理版仅定义 `TestExecutionEngine` 接口不接引擎 |

注：CLAUDE.md 引用的 ADR 完整文档目录（`docs/current/02-architecture/adr/`）在本仓库内未找到，本表以 CLAUDE.md 内嵌摘要为据。
