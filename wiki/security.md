# 安全与多租户

安全基础设施集中在 `promanage-infrastructure/src/main/java/com/promanage/infrastructure/`，核心装配于 `security/SecurityConfig.java`。

## 认证体系（JWT 无状态会话）

- **会话策略**：`SessionCreationPolicy.STATELESS`，禁用 CSRF / HTTP Basic / 表单登录（`SecurityConfig.java:135-151,183-189`），认证完全依赖 Bearer JWT。
- **过滤器链顺序**（`SecurityConfig.java:174-180`）：

```text
SecurityHeadersFilter（CSP/HSTS 安全响应头）
    → RateLimitFilter（限流，先于 JWT 以覆盖认证端点）
    → JwtAuthenticationFilter（解析/校验 Bearer Token，装配 Authentication）
    → UsernamePasswordAuthenticationFilter（占位插入点）
    → 授权规则（authorizeHttpRequests）
```

- **组件分工**（`security/` 目录实测）：`JwtTokenProvider` 生成/校验令牌；`TokenBlacklistService` 维护令牌黑名单（登出与刷新场景）；`JwtAuthenticationEntryPoint` 处理 401；`ProblemDetailAccessDeniedHandler` 以 RFC 9457 ProblemDetail 输出 403（对齐 ADR 0004，`SecurityConfig.java:143-146`）；`DaoAuthenticationProvider` 装配 `UserDetailsService` + `PasswordEncoder`（`SecurityConfig.java:267-273`）。
- **令牌配置**：`JwtTokenProvider` 实际读取的是**无前缀**的 `jwt.*` 键——`${jwt.secret}` 与 `${jwt.expiration:86400000}`（`JwtTokenProvider.java:37,44`），生效配置位于 `application-dev.yml:97-103` 与 `application-prod.yml:94-99`；`application.yml:102-105` 的 `promanage.security.jwt.*` 前缀主代码无消费方。有效期：dev 档案默认 1 小时（`jwt.expiration=3600000`，`application-dev.yml:99`），prod 档案与代码回退值为 24 小时（86400000）。密钥以环境变量 `JWT_SECRET` 注入为主，但 dev 档案提交了回退默认值 `${JWT_SECRET:test-only-not-for-production}`（`application-dev.yml:98`，仅限开发）；生产档案无回退、必须显式提供（`application-prod.yml:95`）。另提供 `JwtSecretGenerator` 辅助生成强密钥。
- **认证端点**（`AuthController.java:52-551`）：`/api/v1/auth` 下的 `login`、`register`、`logout`、`refresh`、`me`、`forgot-password/send-code`、`forgot-password/reset`、`change-password`、`check-password-strength`、`permissions`。

## 授权体系（RBAC + ABAC）

- **公开端点白名单**（`SecurityConfig.java:83-120`）：认证、Swagger/OpenAPI、`/actuator/health`、`/error`、`/ws/notifications`（握手携带 JWT 由 handler 校验）。
- **URL 级规则**（`SecurityConfig.java:154-171`）：`/api/v1/admin/**`、`/api/v1/system/**` 要求 `SUPER_ADMIN`；项目/工作区设置端点要求 `SUPER_ADMIN / ORGANIZATION_ADMIN / PROJECT_ADMIN`；其余 `anyRequest().authenticated()`。
- **方法级权限**：`@EnableMethodSecurity(securedEnabled, jsr250Enabled)`（`SecurityConfig.java:45`）；Controller 用 `@PreAuthorize("hasAuthority('resource:action')")` 权限码 + SpEL 调 `permissionService` 做 ABAC 归属校验（如 `isProjectMember`、`canAccessDocument`，`CLAUDE.md:82-88`）。权限码须先登记于权限码注册表再写代码（`CLAUDE.md:140-143`；注册表文档 `docs/current/04-api/权限码注册表.md` 在本仓库内未找到，位于父级工作区）。
- **角色体系**：仓库权威角色为 **4 个**——SUPER_ADMIN / ORGANIZATION_ADMIN / PROJECT_ADMIN / PROJECT_MEMBER（`V2.0.20__seed_roles.sql:2-3` 声明「权威 4 角色」，该迁移并把非规范角色的用户重映射到 PROJECT_MEMBER、将非规范角色逻辑删除）；`SecurityConfig.java:163-168` 的 URL 规则也只使用 SUPER_ADMIN / ORGANIZATION_ADMIN / PROJECT_ADMIN。`README.md:109-120` 的八角色表（含 EXECUTIVE、EXTERNAL_VENDOR、EXTERNAL_AUDITOR、EXTERNAL_CUSTOMER 等）与主代码不符，已过期。

## 多租户隔离（ADR 0007）

- `TenantInterceptor.preHandle` 从请求解析 organization_id 并 `TenantContext.setTenantId(...)` 注入 ThreadLocal，请求结束 `clear()` 防泄漏（`TenantInterceptor.java:36-77`）。
- 配置开关：`promanage.tenant.isolation-enabled`（默认 true）与 `strict-mode`（默认 true，租户 ID 未设置时抛异常，`application.yml:53-57`）。
- 租户级表必须含 `organization_id` 列，查询/写入强制租户过滤；跨租户默认拒绝（仅 SUPER_ADMIN 特定场景例外），跨租户隔离测试为 CI 强制用例（`CLAUDE.md:130-134`）。核心表补齐租户列的迁移为 `V2.0.26__add_organization_id_to_core_tables.sql`。

## 限流（RateLimitFilter）

`application.yml:111-125`：登录 5 次/分钟、注册 3 次/小时、密码重置 3 次/小时；开关 `RATE_LIMIT_ENABLED` 默认开启。超限抛 `RateLimitExceededException`（common 模块）。

## 安全响应头与 CORS

- **CSP/HSTS**：`SecurityHeadersFilter` 按 `promanage.security.headers` 配置注入（CSP default-src 'self'、frame-src 'none'；HSTS max-age 一年，`application.yml:126-139`）。
- **CORS**：允许来源经 `CORS_ORIGINS` 注入（默认 localhost:3000/5173），`allowCredentials(true)`；`@PostConstruct` fail-fast 校验禁止 `*` 通配来源（违反 CORS 规范即启动失败，`SecurityConfig.java:69-78`）；预检缓存 1 小时。

## 审计与密码策略

- 审计日志：`promanage.audit` 开启异步审计，保留 90 天，跟踪组织/订阅/设置类操作（`application.yml:86-99`）。
- 密码策略：默认最小长度 12、要求特殊字符、会话超时 60 分钟（`application.yml:77-81`）；密码强度检查端点 `/api/v1/auth/check-password-strength`。
