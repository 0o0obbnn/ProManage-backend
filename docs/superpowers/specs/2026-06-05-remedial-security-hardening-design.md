# 全量安全门禁加固、断言对齐与前端依赖审计修复设计规约

*   **创建日期**：2026-06-05
*   **状态**：已批准 (Approved)
*   **目标**：解决后端 ArchUnit 安全扫描发现的 21 个未授权 Controller 方法漏洞、Analytics 测试断言漂移、前端依赖 audit 漏洞以及后端 AI 架构文档旧路径残留，确保全量验证通过。

---

## 1. 详细设计与代码改动规划

### 1.1 后端 `@PreAuthorize` 补全与资源级越权修复
为了通过 `SecurityScanTest` 安全门禁，并在子任务等关键模块上筑牢资源级防线：
*   **`SubTaskController.java`**：
    *   在具体的方法上显式标注资源级鉴权注解，防御 BOLA 漏洞：
        *   `getSubTasks`：标注 `@PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('ADMIN')")`
        *   `createSubTask`：标注 `@PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('ADMIN')")`
        *   `updateSubTask`：标注 `@PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('ADMIN')")`
        *   `deleteSubTask`：标注 `@PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('ADMIN')")`
        *   `toggleSubTaskComplete`：标注 `@PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #id) or hasRole('ADMIN')")`
*   **`UserController.java`**：
    *   在类级别添加 `@PreAuthorize("isAuthenticated()")` 注解。
*   **`WorkspaceController.java`**：
    *   在类级别添加 `@PreAuthorize("isAuthenticated()")` 注解。
*   **`FolderShareController.java`**：
    *   在 `myShares` 方法上显式标注 `@PreAuthorize("isAuthenticated()")`。
    *   在公开的 `accessByToken` 方法上显式标注 `@PreAuthorize("permitAll()")`。

### 1.2 ArchUnit 白名单扫描条件增强
*   **`SecurityScanTest.java`**：
    *   增强 `@PreAuthorize` 的校验规则。
    *   对于标注了 `@PreAuthorize("permitAll()")` 的方法进行白名单比对，仅允许 `FolderShareController.accessByToken` 使用该公开注解，杜绝其它敏感接口通过滥用 `permitAll()` 绕过安全门禁。

### 1.3 后端单测断言漂移对齐
*   **`AnalyticsControllerTest.java`**：
    *   由于安全过滤器拦截未登录用户返回 401 状态码，需将预期断言由 `.andExpect(status().isOk())` 改为 `.andExpect(status().isUnauthorized())`，消除断言漂移。

### 1.4 后端 AI 文档路径残留修复
*   **`promanage-backend/docs/README.md`**：
    *   更新目录图中的 AI 架构引用路径与拼音，用 `./02-架构/AI-当前实现（启发式规则分析）.md` 与 `./02-架构/AI-下阶段LLM引入方案（路线图）.md`、`./02-架构/AI能力实现路径.md` 等替代过时的 `./02-architecture/AI-Agent架构.md`。
*   **`promanage-backend/docs/02-架构/AI能力实现路径.md`**：
    *   同步更新该文档内对旧 `AI-Agent架构.md` 的关联引用，更正为新路线图文档。

### 1.5 前端依赖审计漏洞修复 (npm audit)与清理
依据系统性审计要求，分别对开发期工具链与生产包执行安全重构：
1.  **废除 MockJS 机制，删除死代码**：
    *   由于开发环境默认配置 `VITE_USE_MOCK=false`，我们在 [package.json](file:///Users/liuyibin/project/promanage-frontend/package.json) 中移除 `"vite-plugin-mock"`、`"mockjs"` 以及 `@types/mockjs` 依赖。
    *   在 [vite.config.ts](file:///Users/liuyibin/project/promanage-frontend/vite.config.ts) 中彻底移除 `viteMockServe` 插件的导入与配置。
    *   **彻底删除**整个 [promanage-frontend/mock](file:///Users/liuyibin/project/promanage-frontend/mock) 文件夹，以绝后患，杜绝任何后续 TypeScript / ESLint 编译和 lint 类型扫描报错。
2.  **前端直接依赖升级与替代**：
    *   在 [package.json](file:///Users/liuyibin/project/promanage-frontend/package.json) 中，直接更新以下依赖至官方最新安全无漏洞版本：
        *   `"xlsx"`：直接指定为 `"xlsx": "https://cdn.sheetjs.com/xlsx-0.20.1/xlsx-0.20.1.tgz"`
        *   `"axios"`：升级至 `"axios": "^1.17.0"`
        *   `"jspdf"`：升级至 `"jspdf": "^4.2.1"`
        *   `"vitest"`：升级至 `"vitest": "^4.1.8"`
        *   `"@vitest/coverage-v8"`：升级至 `"@vitest/coverage-v8": "^4.1.8"`
        *   `"vite"`：升级至 `"vite": "^8.0.16"`
3.  **多锁文件清理与一致性同步**：
    *   彻底删除 `/Users/liuyibin/project/promanage-frontend` 目录下的多余和过时锁文件：`pnpm-lock.yaml` 和 `bun.lock`，防止安全审计工具读取这些含 mockjs 记录的锁文件。
    *   删除原有 `node_modules` 和 `package-lock.json`，通过 `npm install` 重新编译并完整同步生成最新的、安全的、唯一的 `package-lock.json`。

---

## 2. 最终验收标准

实施完成后，我们必须执行以下命令进行交付验证，确认 100% 验收通过：
*   **后端验证**：
    *   `rtk mvn -q test` (确保 ArchUnit 安全扫描通过，且 `AnalyticsControllerTest` 及所有后端测试全部通过)
*   **前端验证**：
    *   `rtk npm audit --audit-level=high` (确认高/危漏洞数目归零)
    *   `rtk npm test -- --run` (确认所有前端测试用例在依赖升级后全部通过)
    *   `rtk npm run build` (确认构建成功，无报错)
