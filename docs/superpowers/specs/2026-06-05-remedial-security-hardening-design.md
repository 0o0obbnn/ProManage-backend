# 全量安全门禁加固、断言对齐与前端依赖审计修复设计规约

*   **创建日期**：2026-06-05
*   **状态**：已批准 (Approved)
*   **目标**：解决后端 ArchUnit 安全扫描发现的 21 个未授权 Controller 方法漏洞、Analytics 测试断言漂移、前端依赖 audit 漏洞以及后端 AI 架构文档旧路径残留，确保全量验证通过。

---

## 1. 详细设计与代码改动规划

### 1.1 后端 `@PreAuthorize` 补全
为了通过 `SecurityScanTest` 安全门禁，在 Controller 层进行如下标注：
*   **`SubTaskController.java`**：在类级别添加 `@PreAuthorize("isAuthenticated()")` 注解。
*   **`UserController.java`**：在类级别添加 `@PreAuthorize("isAuthenticated()")` 注解。
*   **`WorkspaceController.java`**：在类级别添加 `@PreAuthorize("isAuthenticated()")` 注解。
*   **`FolderShareController.java`**：
    *   在 `myShares` 方法上显式标注 `@PreAuthorize("isAuthenticated()")`。
    *   在公开的 `accessByToken` 方法上显式标注 `@PreAuthorize("permitAll()")`。这表明该端点是明确对外部免登录公开访问的，同时完美通过 ArchUnit 的 `@PreAuthorize` 存在性检验。

### 1.2 后端单测断言漂移对齐
*   **`AnalyticsControllerTest.java`**：
    *   修改 `getActiveMetrics_shouldThrowUnauthorized_whenNotLoggedIn` 用例。
    *   由于安全过滤器拦截未登录用户返回 401 状态码，需将预期断言由 `.andExpect(status().isOk())` 改为 `.andExpect(status().isUnauthorized())`，消除断言漂移。

### 1.3 后端 AI 文档路径残留修复
*   **`promanage-backend/docs/README.md`**：
    *   更新目录图中的 AI 架构引用路径与拼音，用 `./02-架构/AI-当前实现（启发式规则分析）.md` 与 `./02-架构/AI-下阶段LLM引入方案（路线图）.md`、`./02-架构/AI能力实现路径.md` 等替代过时的 `./02-architecture/AI-Agent架构.md`。
*   **`promanage-backend/docs/02-架构/AI能力实现路径.md`**：
    *   同步更新该文档内对旧 `AI-Agent架构.md` 的关联引用，更正为新路线图文档。

### 1.4 前端依赖审计漏洞修复 (npm audit)
依据系统性审计要求，分别对开发期工具链与生产包执行安全重构：
1.  **废除 MockJS 机制，切断原型污染链**：
    *   由于 Mock 数据开关 `VITE_USE_MOCK` 在开发/生产中均为 `false`，直连后端是联调的唯一和最安全途径。
    *   在 [package.json](file:///Users/liuyibin/project/promanage-frontend/package.json) 中移除 `"vite-plugin-mock"`、`"mockjs"` 以及 `@types/mockjs` 依赖。
    *   在 [vite.config.ts](file:///Users/liuyibin/project/promanage-frontend/vite.config.ts) 中彻底移除 `viteMockServe` 插件的导入与配置，完成依赖与代码净化。
2.  **直接依赖 xlsx 的官方 Tarball 替代**：
    *   在 [package.json](file:///Users/liuyibin/project/promanage-frontend/package.json) 中，将 `"xlsx": "^0.18.5"` 直接更新为官方推荐的最新无漏洞压缩包：
        `"xlsx": "https://cdn.sheetjs.com/xlsx-0.20.1/xlsx-0.20.1.tgz"`。
3.  **Vitest / JsPDF / Axios 漏洞升级**：
    *   将 `vitest` 与 `@vitest/coverage-v8` 升级到安全版本。
    *   将 `jspdf` 升级到最新的安全版本。
    *   将 `axios` 升级到安全的最新稳定版本。
    *   执行 `npm install` 重新生成正确的锁文件并修复其余子依赖。
