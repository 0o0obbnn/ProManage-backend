# 领域事件与异步作业

两者是治理版的两条「承重墙」：ADR 0005（事件驱动 + Transactional Outbox）与 ADR 0006（异步作业框架），代码集中于 `promanage-service/src/main/java/com/promanage/service/event/` 与 `job/`（目录实测）。

## 领域事件（ADR 0005：Transactional Outbox）

设计目标：领域状态变更发布领域事件，通知/审计/活动时间线等**副作用走事件消费者**，不在业务 Service 里直接调用；事件与业务**同事务**入库，保证一致性。

### 链路组件（event/ 目录实测）

| 组件 | 职责 |
|------|------|
| `DomainEventPublisher` | 业务 Service 的发布入口。方法体仅校验事件非 null、随后经 Spring 应用事件发布（`DomainEventPublisher.java:41-48`）；「事务外调用抛 IllegalStateException」只是 javadoc 声明（`DomainEventPublisher.java:36`），代码并无事务守卫——事务外发布的实际效果是 BEFORE_COMMIT 监听器不触发、事件静默丢失（`OutboxEventWriter.java:37-41`） |
| `OutboxEventWriter` | 在事务提交前（BEFORE_COMMIT）把事件写入 `tb_event_outbox`，业务回滚则事件不入库（`DomainEventPublisher.java:13-14` 类注释） |
| `OutboxRelay` | `@Scheduled(fixedDelay = ${promanage.outbox.relay-interval-ms:5000})` 定时中继；经 self 代理触发 `@Transactional(rollbackFor = Exception.class)` 投递（`OutboxRelay.java:57-97`） |
| `EventConsumer` | 消费者基类/契约，**必须幂等** |
| `NotificationEventConsumer` / `AuditEventConsumer` | 通知与审计两个内置消费者 |
| `EventTypeRegistry` / `EventConfig` | 事件类型注册与装配 |

### 事件数据流

```mermaid
sequenceDiagram
    participant S as 业务 Service（事务内）
    participant P as DomainEventPublisher
    participant W as OutboxEventWriter
    participant DB as tb_event_outbox
    participant R as OutboxRelay(@Scheduled 5s)
    participant C as EventConsumer（幂等）
    participant N as NotificationDeliveryChannel

    S->>P: publish(new ChangeApprovedEvent(...))
    P->>W: Spring 应用事件（BEFORE_COMMIT）
    W->>DB: 同事务 INSERT outbox
    Note over W,DB: 业务回滚 → 事件不入库
    R->>DB: 轮询待投递事件
    R->>C: 事务内投递（self 代理）
    C->>N: Email / Slack / Teams / Webhook 外发
    C->>DB: tb_event_consumed 去重记录
```

配套数据表：`tb_event_outbox`（V2.0.7 迁移创建）与 `tb_event_consumed`（V2.0.8 迁移创建）。

### 消费端渠道（notification/ 目录实测）

`NotificationDeliveryChannel` 接口抽象投递渠道，内置 `EmailNotificationDeliveryChannel`、`SlackNotificationDeliveryChannel`、`TeamsNotificationDeliveryChannel`、`WebhookNotificationDeliveryChannel` 四个实现，投递结果统一为 `DeliveryResult`。组织级通知偏好（邮件/站内/WebSocket 开关、摘要频率）由 `application.yml:71-76` 提供默认值。

## 异步作业框架（ADR 0006）

长任务（批量操作、导入导出、未来测试执行、AI 生成等）**禁止用同步 HTTP 承载**，统一走作业模式：

- **对外契约**：`202 Accepted` + `GET /api/v1/jobs/{id}` 轮询（`CLAUDE.md:127-129`；API 侧对应 `JobController`，controller 目录实测存在）。
- **状态机**：`PENDING → RUNNING → SUCCEEDED | FAILED | CANCELLED`（`JobStatus` 枚举位于 common 模块 `common/enums/JobStatus.java`）。
- **SPI 结构**（job/ 目录实测）：
  - `JobHandler` —— 作业处理器接口（扩展点）
  - `JobHandlerRegistry` —— 处理器注册表
  - `JobService` —— 作业生命周期管理（调度、状态流转）
  - `JobContext` / `JobResult` / `JobProgressNotifier` —— 执行上下文、结果与进度通知
  - `NoopJobHandler` —— 空实现（默认占位）
- **持久化**：`tb_job` 表（V2.0.9 迁移创建）。

## 可插拔测试执行引擎（ADR 0008，仅预留）

测试域表预留 `engine_type / source / review_status / result_json / artifact_ref` 字段（common 枚举 `EngineType`、`TestCaseSource`、`ReviewStatus` 对应）；治理版只定义 `TestExecutionEngine` 接口，不接具体引擎（`CLAUDE.md:136-139`）。

## 质量保障关联

父 POM 的变异测试（PIT）虽默认 `skip=true`，但目标类**专挑 event 与 job 两个包**（`targetClasses: com.promanage.service.event.* / job.*`，`pom.xml:419-429`）——这两条链路是防假测试的重点关照对象；`ApplicationModules.verify()` 架构测试作为 CI 门禁守护模块边界（ADR 0003）。
