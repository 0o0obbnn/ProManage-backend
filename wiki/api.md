# REST API 概览

全部 39 个 Controller 位于 `promanage-api/src/main/java/com/promanage/api/controller/`（`ls *.java | wc -l` = 39，且均带 `@RestController`/`@Controller` 注解），统一前缀 `/api/v1`，文档入口 Swagger UI：<http://localhost:8080/swagger-ui.html>（OpenAPI 快照随仓库提供于 `promanage-api/src/main/resources/openapi.json`）。

## 按业务域分组的 Controller 清单

| 业务域 | Controller | 端点前缀 |
|--------|-----------|---------|
| 认证 | AuthController | `/api/v1/auth`（login/register/logout/refresh/me/forgot-password/change-password/check-password-strength/permissions，`AuthController.java:52-551`） |
| 用户 | UserController | `/api/v1/users` |
| 组织/工作区 | OrganizationController, OrganizationAdminController, WorkspaceController | `/api/v1/organizations` 等 |
| 权限 | PermissionController | `/api/v1/permissions`（`PermissionController.java:36`） |
| 策略 | PolicyController | `/api/v1/admin/policies`（`PolicyController.java:26`） |
| 项目 | ProjectController | `/api/v1/projects` |
| 任务 | TaskActionController, TaskQueryController, SubTaskController, TaskTimeTrackingController | `/api/v1/tasks`（读写分离 CQRS 风格） |
| 文档 | DocumentActionController, DocumentQueryController, DocumentVersionController, DocumentAttachmentController, DocumentCommentController, DocumentRelationController, DocumentEditSessionController, UploadSessionController, FolderShareController | `/api/v1/documents` 族 |
| 变更 | ChangeRequestController | `/api/v1/change-requests` |
| 测试 | TestCaseController, TestPlanController, BugController, TestController | `/api/v1/test-cases` 族 |
| 通知/订阅 | NotificationController, NotificationRuleController, SubscriptionController, InboxController, TagController | `/api/v1/notifications` 族 |
| 搜索 | SearchController | `/api/v1/search` |
| 仪表盘 | DashboardController, AnalyticsController | `/api/v1/dashboard` 族 |
| 管理后台 | AdminController | `/api/v1/admin`（仅 SUPER_ADMIN，`SecurityConfig.java:163`） |
| 异步作业 | JobController | `/api/v1/jobs`（ADR 0006） |
| 事件接入 | EventIngestController | 前端事件上报 |
| 许可证/AI | LicenseController, AIGenerationController | 各自前缀 |

（业务域归属综合 `README.md:88-103` 与 controller 目录实际文件清单整理。）

## 响应与错误契约

- **成功响应**：统一 `Result<T>` 封装（`common/domain/Result.java:27`），字段 `code / message / data`，`@JsonInclude(NON_NULL)` 省略空值；分页配套 `PageResult`。
- **治理版方向（ADR 0004，`CLAUDE.md:116-122`）**：错误响应迁移到 `application/problem+json`（RFC 9457）+ 正确 HTTP 状态码，不再用 `Result<T>` 包错误；成功数据直返；分页统一 `{items, page, size, total}`。`ProblemDetailAccessDeniedHandler` 已对 403 生效（`SecurityConfig.java:143-146`）。当前两套并存，新端点按 ADR 0004 执行。
- **幂等**：非幂等写操作支持 `Idempotency-Key` 请求头（common 模块 `@Idempotent` 注解）。
- **枚举**：DB 存 Integer，API 层一律 String（UPPER_SNAKE），禁止暴露整数码。

## 鉴权与访问控制

- 除白名单（登录/注册/刷新/Swagger/健康检查等，`SecurityConfig.java:83-120`）外全部需认证。
- 方法级 `@PreAuthorize("hasAuthority('resource:action')")` 权限码 + `permissionService` ABAC 归属校验（如 `canAccessDocument`）；公开只读资源走 `/api/v1/documents/public/**`、`/api/v1/projects/public/**`（`SecurityConfig.java:159-160`）。
- WebSocket 通知端点 `/ws/notifications` 握手携带 JWT（`SecurityConfig.java:118-119`）。

## 可选外部服务的 API 影响

- **搜索**：`SearchController` 背后是 `SearchBackend` 接口的双后端（`DatabaseSearchBackend` / `ElasticsearchSearchBackend`）；ES 为可选件，主类显式排除其自动装配（`ProManageApplication.java:29-33`），未配置时自动降级数据库搜索。
- **文件**：上传经 `UploadSessionController` 分片会话管理，底层 MinIO 经 `minio.enabled` 开关，禁用时回退占位符 URL（`application.yml:164-170`）；上传上限 500MB（`application.yml:26-29`）。

## API 文档与契约资产

- Swagger UI：`/swagger-ui.html`；OpenAPI JSON：`/v3/api-docs`（启动横幅 `ProManageApplication.java:71-74`）。
- `promanage-api/src/main/resources/openapi.json` 提供随仓库版本的接口快照。
- CLAUDE.md 引用的 `docs/current/04-api/ENUM_REGISTRY.md` 与权限码注册表位于父级工作区文档，本仓库内未找到。

## 管理与运维端点

- Actuator：`/actuator/health`、`/actuator/info`、`/actuator/metrics`、`/actuator/prometheus`（Prometheus 指标导出开启，`application.yml:142-161`）。
- H2 控制台（仅开发）：`/h2-console`。
