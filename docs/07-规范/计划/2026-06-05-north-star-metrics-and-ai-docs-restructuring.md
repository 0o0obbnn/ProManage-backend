---
kind: 工作
status: 进行中
updated: 2026-06-05
---

# Design Spec: ProManage Stage 2 - Telemetry Metrics and AI Docs Restructuring

*   **Date**: 2026-06-05
*   **Version**: 1.0.0
*   **Status**: Approved
*   **Scope**: ProManage Backend & Frontend

---

## 1. Context and Goals

Stage 2 focuses on bridging the gap between telemetry metrics collected via `/api/v1/events/batch` and their aggregation/presentation on the high-level dashboard. It also resolves misleading AI Agent descriptions in documentation and fixes a lack of reactivity in the frontend role switching logic.

The goals of this fix are:
1.  **Ingest and Aggregate Metrics (WAT/WAU)**: Perform scheduled aggregation of telemetry data (Weekly Active Teams and Weekly Active Users) over the past 7 days.
2.  **Expose Metrics API**: Provide an authenticated REST endpoint `/api/v1/analytics/active-metrics` to output WAU and WAT for the current organization.
3.  **Document Real AI Capabilities**: Restructure the AI architectural documentation to clearly describe the current rule-based heuristic implementation while laying out a realistic roadmap for LangChain4j and LLM/RAG integration.
4.  **Fix Dashboard Reactivity**: Bind the dashboard workbench presentation to `scopeStore.effectiveRole` so that preview role changes are reflected immediately.

---

## 2. Detailed Technical Design

### 2.1 Backend Metric Aggregation Pipeline

1.  **Add Mapper Queries**:
    Add the WAU and WAT query methods in `UserEventMapper.java`:
    ```java
    @Select("SELECT COUNT(DISTINCT user_id) FROM tb_user_event WHERE occurred_at >= #{since} AND organization_id = #{orgId}")
    int countActiveUsers(@Param("since") LocalDateTime since, @Param("orgId") Long orgId);

    @Select("SELECT COUNT(DISTINCT team_id) FROM tb_user_event WHERE occurred_at >= #{since} AND organization_id = #{orgId} AND team_id IS NOT NULL")
    int countActiveTeams(@Param("since") LocalDateTime since, @Param("orgId") Long orgId);
    ```

2.  **Add `ActiveMetricsScheduler` Component**:
    Create a component `com.promanage.service.impl.ActiveMetricsScheduler` containing:
    *   An in-memory thread-safe cache `metricsCache` mapping `orgId -> (metricName -> value)`.
    *   A scheduled method `calculateMetrics()` annotated with `@Scheduled(fixedRate = 86400000)` (running every 24 hours, and triggered initially via `@PostConstruct`).
    *   Getter method `getMetricsForOrg(Long orgId)` reading from the cache.

3.  **Expose REST API in `AnalyticsController`**:
    Add the `getActiveMetrics` method:
    *   **Route**: `GET /api/v1/analytics/active-metrics`
    *   **Authorization**: `@PreAuthorize("isAuthenticated()")`
    *   **Body**: Returns `Result.success(activeMetricsScheduler.getMetricsForOrg(orgId))` where `orgId = 1L` is the default.

### 2.2 AI Documentation Restructuring

1.  **Archiving Legacy Doc**:
    *   Move `docs/02-架构/AI-Agent架构.md` to `docs/archive/评审/AI-Agent架构-legacy.md`.
2.  **Writing Heuristic Engine Doc**:
    *   Create the historical source now archived at `docs/archive/合并来源/2026-06-18-架构/AI-当前实现（启发式规则分析）.md`; its current conclusions live in `docs/02-架构/AI能力实现路径.md`.
3.  **Writing LLM Roadmap Doc**:
    *   Create the historical source now archived at `docs/archive/合并来源/2026-06-18-架构/AI-下阶段LLM引入方案（路线图）.md`; its current roadmap lives in `docs/02-架构/AI能力实现路径.md`.

### 2.3 Frontend Dashboard Reactivity

*   In `promanage-frontend/src/views/dashboard/index.vue`:
    *   Remove the static initialization of `agentStore.activeRole` from the setup body.
    *   Add a `watch` on `scopeStore.effectiveRole` with `{ immediate: true }` to dynamically assign `agentStore.activeRole`:
        ```typescript
        watch(
          () => scopeStore.effectiveRole,
          (newRole) => {
            if (newRole === 'PROJECT_MANAGER' || newRole === 'SUPER_ADMIN') {
              agentStore.activeRole = 'ROLE_PROJECT_MANAGER'
            } else if (newRole === 'DEVELOPER') {
              agentStore.activeRole = 'ROLE_DEVELOPER'
            } else if (newRole === 'QA') {
              agentStore.activeRole = 'ROLE_QA'
            }
          },
          { immediate: true }
        )
        ```

---

## 3. Verification Plan

1.  **Reactivity Verification**: Run a mock of role switches in the browser (or run Playwright E2E tests if available) to ensure that the PM/QA/Dev workbenches redraw correctly when `effectiveRole` changes.
2.  **API Verification**: Access the local `/api/v1/analytics/active-metrics` endpoint to ensure WAU/WAT values are returned correctly.
