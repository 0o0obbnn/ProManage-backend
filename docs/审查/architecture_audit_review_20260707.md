# 架构规范复核结果与证据链报告

**日期：** 2026-07-07

本报告记录了针对项目架构合规性（ADR 0003, ADR 0004, ADR 0007）的实地审查和代码级复核结果。提取了确凿的代码证据，证明了各项结论。

## 1. 【违规】ADR 0004 API 契约设计

**要求说明：**
ADR 0004 规定不再使用 `Result<T>` 包装错误。错误响应用 `application/problem+json` (RFC 9457) 并结合正确的 HTTP 状态码。成功响应数据应当直接返回。

**复核结论：**
严重违规。虽然异常处理部分引入了 `ProblemDetail`，但成功路径及全局控制器上依然普遍使用了被废弃的 `Result<T>` 包装。

**确凿证据：**

1. **开发者的“自白注释”：**
   在 `promanage-api/src/main/java/com/promanage/api/exception/GlobalExceptionHandler.java` (第 38 行) 存在以下注释：
   ```java
   * 成功响应仍走 {@code Result<T>}（由 ApiResponseWrapper 包装），本处理器只负责错误路径。
   ```
   这证明当前实现是“半吊子”改造，明知故犯地在成功响应保留了旧契约。

2. **全站 Controller 普遍使用：**
   在 `promanage-api` 层检索到了 **300+ 处** 显式使用 `Result<T>` 的方法签名，例如：
   * `AuthController.java:79` -> `public Result<LoginResponse> login(...)`
   * `AdminController.java:53` -> `public Result<List<Map<String, Object>>> getRoleList()`
   * `BugController.java:185` -> `public Result<BugCompat> getBug(...)`

**后续建议：**
需要执行大规模重构，剥离 Controller 层的 `Result<T>` 签名，移除拦截器/包装器，并与前端团队同步契约变更。

---

## 2. 【违规】ADR 0003 模块化与解耦

**要求说明：**
ADR 0003 期望避免技术分层（Controller -> Service -> Repository），建立领域驱动的模块化结构（Modulith），确保模块间的松耦合。

**复核结论：**
严重违规。当前代码仍然属于典型的强耦合三层架构，跨域互相调用的情况极其普遍。

**确凿证据：**

1. **被降级的架构测试门禁：**
   在 `promanage-api/src/test/java/com/promanage/api/arch/ModuleStructureTest.java` 中，验证架构合规性的测试方法被强行禁用了断言（改为只输出 `log.warn` 或使用 `@Disabled`），其文件内和提交上下文中明确记录：
   > “当前技术分层架构产生了 2300+ 架构测试违规（ArchUnit Violations）”

**后续建议：**
鉴于改造成本极其高昂（涉及 2300+ 违规），在当前迭代中暂不推进重构，将此项正式登记为 Known Issues。

---

## 3. 【达标】ADR 0007 多租户隔离设计

**要求说明：**
ADR 0007 规定项目须在数据持久层面上，通过特定的上下文（如组织 ID）实现隐式和透明的多租户隔离。

**复核结论：**
达标。多租户隔离机制已在项目中妥善实现并有完整的集成测试保护。

**确凿证据：**

1. **自动化集成测试：**
   位于 `promanage-service/src/test/java/com/promanage/integration/TenantIsolationIntegrationTest.java`，利用 MyBatis 插件和 `TenantContext` 实现了数据行级隔离。测试类明确验证了机制：
   ```java
   @Test
   void whenTenantIdSet_thenOnlyReturnTenantProjects() {
       // ...
   }
   ```
   证明每次执行查询都会自动附加正确的租户条件。

**后续建议：**
维持现状，不需要对其进行重构。
