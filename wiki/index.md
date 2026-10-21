# ProManage Backend

ProManage Backend 是一套基于 **Spring Boot 3.5.6 + Java 21** 的 Maven 多模块单体育后端，为 ProManage 项目管理系统提供项目管理、文档管理、任务管理、变更管理、测试管理、通知协作等业务的 REST API（`README.md:3`）。当前处于「治理版」开发期，遵循一组以 ADR 固化的架构承重墙（领域模块化单体、RFC 9457 错误契约、Transactional Outbox、异步作业框架、多租户隔离、可插拔测试执行引擎，见 `CLAUDE.md:106-143`）。

## 技术栈

| 技术 | 版本 | 用途 | 出处 |
|------|------|------|------|
| Spring Boot | 3.5.6 | 核心框架（spring-boot-starter-parent） | `pom.xml:9-13` |
| Java | 21 | 开发语言（maven.compiler.release=21） | `pom.xml:32-37` |
| Spring Modulith | 1.4.1（BOM） | 模块边界治理（ADR 0003） | `pom.xml:90-97` |
| PostgreSQL / H2 | PG 15+ / H2（PostgreSQL 兼容模式） | 生产 / 开发数据库 | `application.yml:13` |
| MyBatis-Plus | 3.5.9 | ORM | `pom.xml:44` |
| Flyway | 10.12.0 | 数据库迁移 | `pom.xml:46` |
| Caffeine | 3.1.8 | 本地缓存 | `pom.xml:49` |
| Redisson | 3.30.0 | 分布式缓存（可选） | `pom.xml:50` |
| Elasticsearch | 8.13.4 | 全文搜索（可选，可降级数据库搜索） | `pom.xml:53` |
| MinIO | 8.5.9 | 文件存储（可选） | `pom.xml:56` |
| JWT (jjwt) | 0.12.5 | 认证授权 | `pom.xml:60` |
| SpringDoc OpenAPI | 2.8.17 | API 文档 | `pom.xml:64` |
| Lombok + MapStruct | 1.18.36 / 1.5.5 | 代码生成 | `pom.xml:67-68` |

## 目录结构说明

```
promanage-backend/
├── pom.xml                    # 父 POM：5 个子模块、依赖管理、质量插件（Checkstyle/PMD/JaCoCo/PIT）
├── promanage-common/          # 通用层：Result<T>/ResultCode、异常体系、User 实体、枚举、注解
├── promanage-dto/             # 早期 DTO（Organization/Project 相关），依赖 common
├── promanage-infrastructure/  # 横切层：Security、JWT、CORS、租户隔离、缓存、MinIO、过滤器
├── promanage-service/         # 核心业务：53 个实体、Mapper、47 个 Service 接口 + 59 个实现、
│                              #   事件（outbox）、作业框架、搜索/通知/预览抽象、Flyway 迁移
├── promanage-api/             # REST 层：39 个 Controller、API 级 DTO、启动入口 ProManageApplication
├── docs/                      # 仓库内文档（superpowers/plans、审查记录）
├── scripts/ · db/ · data/     # 脚本与数据
├── checkstyle.xml · pmd-ruleset.xml · sonar-project.properties  # 质量门禁配置
└── CLAUDE.md                  # 架构概览、常用命令与治理版规范（编码代理指引）
```

说明：`CLAUDE.md:109` 引用的 `docs/current/02-architecture/` 完整 ADR 文档路径在本仓库内未找到（本仓库 `docs/` 下仅有 `superpowers/plans` 与 `审查` 目录）；父级工作区 `promanage/docs/current/` 存在其他规范文档，但不属于本仓库。

## 快速上手

```bash
# 编译（静默模式）
mvn compile -q

# 运行全部测试
mvn test

# 运行单个测试类
mvn test -Dtest=AuthControllerTest -pl promanage-api

# 启动（开发环境 dev 档案：H2 文件库 ./data/promanage-dev，端口 8080）
mvn spring-boot:run -pl promanage-api

# 打包（跳过测试）
mvn package -DskipTests -pl promanage-api
```

命令出处：`README.md:38-50`、`CLAUDE.md:13-36`。启动入口为 `promanage-api/src/main/java/com/promanage/ProManageApplication.java:41`。

- 应用：<http://localhost:8080>
- Swagger UI：<http://localhost:8080/swagger-ui.html>（OpenAPI JSON 也随仓库提供于 `promanage-api/src/main/resources/openapi.json`）
- H2 控制台：`/h2-console`（仅开发环境，`README.md:55`）
- 健康检查：`/actuator/health`（`ProManageApplication.java:74`）

环境说明：

- 默认 profile 为 `dev`（`application.yml:9`）。dev 档案将数据源覆盖为 **H2 文件库** `jdbc:h2:file:./data/promanage-dev`（`application-dev.yml:5`），schema 由 `spring.sql.init` 加载 `db/h2/dev-auth-bootstrap.sql` 构建（`application-dev.yml:27-30`）；`application.yml:13` 的 `jdbc:h2:mem:promanage`（内存库）仅是未被 dev 覆盖前的 base 默认值。PostgreSQL 档案为 `application-dev-pg.yml` / `application-prod.yml`，Flyway 在 base H2 档案下关闭、PG 档案下显式开启（`application.yml:31-33`）。
- 敏感配置以环境变量注入为主（`JWT_SECRET`、`MINIO_ACCESS_KEY`、`DB_URL` 等）；但注意 `application-dev.yml:98` 提交了开发档案的默认回退值 `${JWT_SECRET:test-only-not-for-production}`（仅限开发使用；生产档案 `application-prod.yml:95` 无回退、必须显式提供）。
- 代码质量：Checkstyle 违规即构建失败（`failsOnError=true`，`pom.xml:316`）；PMD 渐进活化仅告警（`pom.xml:338`）；JaCoCo 全局底线 LINE/BRANCH ≥ 12%（`pom.xml:385-399`）。

## Wiki 页面导航

- [系统架构](./architecture.md) —— 整体架构图、核心模块交互、三条关键数据流、治理版 ADR 承重墙
- [模块与代码组织](./modules.md) —— Maven 五模块依赖链与各模块内部包结构
- [安全与多租户](./security.md) —— JWT 过滤器链、RBAC + ABAC 权限、租户隔离、限流与安全响应头
- [数据模型与数据库迁移](./data-model.md) —— Flyway 规范、业务域核心表、实体层约定
- [领域事件与异步作业](./event-job.md) —— Transactional Outbox 事件链路与 Job 框架
- [REST API 概览](./api.md) —— Controller 端点清单、响应与错误契约、Swagger 入口
