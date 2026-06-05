---
kind: 工作
status: 完成
updated: 2026-05-21
---

# Phase11 Week1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 启动 Phase11，先打通 F-001 用户事件采集最小可用链路，并同步建立 Phase11 执行跟踪。

**Architecture:** 采用“最小可用闭环”策略：先完成 `EventIngestController -> UserEventService -> tb_user_event` 入库链路，不在本任务引入 MQ/聚合任务。组织隔离通过 `currentUserId -> IUserService.getById -> organizationId` 绑定。

**Tech Stack:** Spring Boot, MyBatis-Plus, Flyway, JUnit5, Mockito

---

### Task 1: F-001 事件采集入库链路（MVP）

**Files:**
- Create: `promanage-service/src/main/resources/db/migration/V1.0.20__create_user_event_table.sql`
- Create: `promanage-service/src/main/java/com/promanage/service/entity/UserEvent.java`
- Create: `promanage-service/src/main/java/com/promanage/service/mapper/UserEventMapper.java`
- Create: `promanage-service/src/main/java/com/promanage/service/dto/request/UserEventPayloadRequest.java`
- Create: `promanage-service/src/main/java/com/promanage/service/dto/request/UserEventBatchRequest.java`
- Create: `promanage-service/src/main/java/com/promanage/service/service/IUserEventService.java`
- Create: `promanage-service/src/main/java/com/promanage/service/impl/UserEventServiceImpl.java`
- Create: `promanage-api/src/main/java/com/promanage/api/dto/response/EventIngestResponse.java`
- Create: `promanage-api/src/main/java/com/promanage/api/controller/EventIngestController.java`
- Test: `promanage-service/src/test/java/com/promanage/service/impl/UserEventServiceImplTest.java`
- Test: `promanage-api/src/test/java/com/promanage/api/controller/EventIngestControllerTest.java`

- [x] **Step 1: 新增 `tb_user_event` Flyway 迁移**
- [x] **Step 2: 新增 UserEvent 实体与 Mapper**
- [x] **Step 3: 新增批量事件请求 DTO 与服务接口**
- [x] **Step 4: 实现 UserEventService（批量上限/组织绑定/序列化/入库）**
- [x] **Step 5: 暴露 `POST /api/v1/events/batch` 控制器**
- [x] **Step 6: 补充 service 与 controller 单测**
- [x] **Step 7: 运行定向测试并记录结果**

### Task 2: Phase11 跟踪信息同步

**Files:**
- Modify: `docs/07-codex/PLANS.md`
- Modify: `docs/07-codex/TASKS.md`

- [x] **Step 1: 在 PLANS 中新增 Phase11 计划入口**
- [x] **Step 2: 在 TASKS 中新增 F-001/F-003/F-004/F-002/F-006 跟踪项**
- [x] **Step 3: 更新“最后更新”日期为 2026-05-21**

### Verification

- [x] Run: `rtk mvn -q -pl promanage-service,promanage-api test -Dtest=UserEventServiceImplTest,EventIngestControllerTest`
Expected: 两个新增测试类全部通过。

- [x] Run: `rtk mvn -q -pl promanage-service,promanage-api -DskipTests package`
Expected: 模块编译通过，无新增编译错误。
