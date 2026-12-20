# 模块与代码组织

Maven 父 POM（`pom.xml:23-29`）声明五个子模块，依赖方向自下而上、单向无环（以下依赖关系逐一读自各模块 `pom.xml` 实测验证）：

```mermaid
flowchart BT
    common["promanage-common"]
    dto["promanage-dto"]
    infra["promanage-infrastructure"]
    service["promanage-service"]
    api["promanage-api"]

    dto --> common
    infra --> common
    service --> common
    service --> dto
    service --> infra
    api --> common
    api --> dto
    api --> infra
    api --> service
```

## promanage-common —— 通用工具层

无内部依赖的最底层模块。关键内容（目录实测）：

- `domain/`：`Result<T>`（统一响应，code/message/data，`common/domain/Result.java:27`）、`ResultCode`；`wrapper/ApiResponseWrapper`、`PageResult`
- `exception/`：`BusinessException`、`RateLimitExceededException`
- `entity/`：`User`、`Organization`、`BaseEntity`（公共审计基类）
- `enums/`：约 20 个业务枚举（TaskStatus、DocumentStatus、ProjectStatus、ChangeRequestStatus、JobStatus、EngineType、AiThreadStatus 等）
- `annotation/`：`@Idempotent`（幂等键）、`@PolicyEnforced`（目录实测仅这两个注解）
- `audit/`：`@Auditable`；`websocket/WebSocketMessage`、`util/`（PasswordGenerator、IpUtils）、`config/`（UploadProperties、UserProperties）

## promanage-dto —— 早期 DTO 层

仅依赖 common。存放早期 Organization/Project 相关 DTO，README 与 CLAUDE.md 均注明「部分已迁移到 service 模块」（`README.md:27`），属过渡性存量代码。

## promanage-infrastructure —— 横切关注点层

依赖 common。包结构（目录实测）：

- `security/`：`SecurityConfig`（过滤器链与授权规则）、`JwtAuthenticationFilter`、`JwtTokenProvider`、`TokenBlacklistService`（登出/刷新令牌黑名单）、`CustomUserDetails`、`SecurityUtils`、`JwtAuthenticationEntryPoint`、`ProblemDetailAccessDeniedHandler`（RFC 9457 403）、`@RequirePermission`
- `tenant/`：`TenantContext`（ThreadLocal 租户上下文）+ `TenantInterceptor`（从请求解析 organization_id 并注入上下文）
- `filter/`：`RateLimitFilter`、`SecurityHeadersFilter`
- `cache/`、`config/`、`minio/`（`MinioProperties`，经 `@EnableConfigurationProperties` 在主类装配，`ProManageApplication.java:40`）、`interceptor/`

## promanage-service —— 核心业务层

依赖 common + dto + infrastructure，是体量最大的模块。内部包结构（`CLAUDE.md:59-69` 结合目录实测）：

- `entity/`：53 个 MyBatis-Plus 实体，`@TableName("tb_xxx")` 映射、`@TableField` 字段映射
- `mapper/`：Mapper 接口，继承 `BaseMapper<T>`；主类 `@MapperScan` 仅扫此包（`ProManageApplication.java:35`）
- `I*Service` 接口（合计 47 个）：46 个直接位于模块根包 `com.promanage.service`（与 `entity/`、`impl/`、`mapper/` 等子目录并列），另有 `service/` 子包 1 个（`IAiAgentService.java`，目录实测）
- `impl/`（`XxxServiceImpl`，59 个实现文件）
- `dto/request/`、`dto/response/`：业务 DTO
- `event/`：领域事件链路 —— `DomainEventPublisher`、`OutboxEventWriter`、`OutboxRelay`、`EventConsumer`、`NotificationEventConsumer`、`AuditEventConsumer`、`EventTypeRegistry`、`EventConfig`
- `job/`：异步作业框架 —— `JobHandler` SPI、`JobHandlerRegistry`、`JobService`、`JobContext`、`JobResult`、`JobProgressNotifier`
- `search/`：`SearchBackend` 接口 + `DatabaseSearchBackend` / `ElasticsearchSearchBackend` + `SearchIndexingService`
- `notification/`：`NotificationDeliveryChannel` 接口 + Email / Slack / Teams / Webhook 四实现
- `preview/`：`DocumentPreviewRenderer` 渲染器链（Pdf / Text / Unsupported）
- `aspect/`、`strategy/`、`converter/`（MapStruct）
- `resources/db/migration/`：Flyway 迁移脚本（详见[数据模型页](./data-model.md)）

## promanage-api —— REST 层

依赖全部四个模块，含启动入口 `com.promanage.ProManageApplication`。内部包结构（`CLAUDE.md:71-75` 结合目录实测）：

- `controller/`：39 个 Controller（清单见[REST API 概览](./api.md)），统一返回 `Result<T>`
- `dto/response/`、`dto/request/`：API 级 DTO（`@Builder` + `@JsonProperty`）
- `config/`：Spring 配置类（Security、WebSocket、CORS 等）
- `websocket/`：WebSocket 端点（`/ws/notifications`，握手在 SecurityConfig 中放行、由 handler 校验 JWT，`SecurityConfig.java:118-119`）
- `exception/`：API 层异常处理
- `resources/`：多 profile 配置（`application.yml` + dev/dev-pg/integration/prod/test）、`openapi.json`、`logback-spring.xml`

## 分层与命名约定（README.md:141-147、CLAUDE.md:77-100）

- 依赖注入一律构造器注入（`@RequiredArgsConstructor`），不使用字段 `@Autowired`
- 所有 Controller 返回 `Result<T>`；业务异常抛 `BusinessException(ResultCode, message)`
- Service 层经 `SecurityUtils.getCurrentUserId()` 获取当前用户
- 缓存用 Spring Cache + Caffeine（`@Cacheable` / `@CacheEvict`，缓存名如 `documents`、`documentVersions`）
- MyBatis-Plus 全局配置：逻辑删除字段 `deleted`、主键 `id-type: auto`（`application.yml:36-49`）
