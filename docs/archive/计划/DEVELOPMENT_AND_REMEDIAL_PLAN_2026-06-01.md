---
kind: 工作
status: 待办
updated: 2026-06-04
---

# ProManage 综合开发、修复与验证方案计划书

> **日期**：2026-06-01  
> **状态**：草案 (Draft)  
> **文档ID**：`DEVELOPMENT_AND_REMEDIAL_PLAN_2026-06-01`  
> **核心目标**：根据前后端最新评估审查结果，系统性解决后端高耦合/超大类、前端高ESLint警告/低覆盖率/XSS风险以及前后端联调路径不一致等问题，保障系统实质性高质交付。

---

## 📊 1. 前后端进度与健康度总览

根据 2026-06-01 最新评估：

| 维度 | 后端 (promanage-backend) | 前端 (promanage-frontend) |
|---|---|---|
| **估算完成度** | 🟢 **90-95%** | 🟡 **75-80%** (联调通过率约 48%) |
| **主要技术栈** | Spring Boot 3.5.6 + Java 21 | Vue 3.5 + TypeScript 5.8 + Vite 7 |
| **代码规模** | 551 个物理文件 / 4,214 个图节点 | ~70+ 组件 / 34 个路由 / 15 个 Pinia Store |
| **测试覆盖** | 75+ 测试类 (单元+集成) | ~20 单元测试 + 8 E2E 规范 (执行率低) |
| **CI/CD** | ✅ GitHub Workflows + 静态分析门槛 | ✅ CI (Eslint lint + Unit Test + Vite Build) |
| **架构评估** | ⚠️ 控制器与服务实现高耦合，且存在超大类 | ⚠️ 测试覆盖率不足，存在 XSS 漏洞与高警告 |

---

## 🔍 2. 评估审查结果与技术债务清单

### 2.1 后端 (Backend) 关键缺陷与债权

> [!WARNING]
> **P0/P1 架构债务：控制器高耦合与超大类**
> 
> 1. **Controller-Service 高耦合**：图分析显示 `controller-request` 社区与 `impl-id` 社区存在 **409 条直接调用边**，表明控制器层绕过了 Service 接口层，直接依赖了具体的 Service 实现类。
> 2. **超大控制器文件**：
>    - [TaskController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/TaskController.java)：**1,122 行** (项目约定上限 800 行，PMD 限制 1,000 行)。
>    - [DocumentController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java)：**1,016 行**。
> 3. **控制器直接依赖 MyBatis Mapper**：
>    - [DocumentController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java) 中直接注入了 `CommentMapper` (行 81)，并绕过 Service 层直接进行 `commentMapper.insert(comment)` 等 DB 操作。这严重违反了三层架构规范。

> [!NOTE]
> **P2 目录规范与包分割缺陷**
> 
> 1. **包分割 (Split Packages)**：服务实现类与接口混杂在两个不同层级的目录中。
>    - 核心实现位于 `promanage-service/.../impl/` (40个文件)。
>    - 嵌套实现位于 `promanage-service/.../service/impl/` (9个文件)。
> 2. **命名不规范**：`NotificationSendService` (服务类) 命名缺少 `I` 前缀，不符合项目统一的接口命名规范。

> [!IMPORTANT]
> **P1/P2 测试覆盖漏洞 (Testing Gaps)**
> 
> 1. **核心控制器无测试**：最庞大的 [TaskController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/TaskController.java) (1,122 行) 和 `TestCaseController` (39KB) **完全没有任何测试文件**。
> 2. **服务实现层缺失测试**：18 个 Service 实现类 (约占总数 45%) 缺失单测。包括关键的 `DashboardServiceImpl` (24KB 核心指标计算类) 以及 `RoleServiceImpl`。

---

### 2.2 前端 (Frontend) 关键缺陷与债权

> [!CAUTION]
> **P0 安全隐患：XSS 注入漏洞**
> 
> 代码分析显示前端有 3 处使用 `v-html` 渲染由用户或 AI 代理生成的内容，未经过 Sanitizer 过滤，存在高危存储型/反射型 XSS 漏洞：
> 1. `GenerativeView` (渲染 AI 输出内容)
> 2. `bug.vue` (缺陷描述展示)
> 3. `AIDraftOverlay` (草稿覆盖层)

> [!WARNING]
> **P1/P2 代码规范与联调缺失**
> 
> 1. **联调接口通过率低**：仅约 48% 接口通过联调测试。部分模块（如测试用例管理）因路径不匹配（前端期待 `/test/cases/`，后端提供 `/test-cases/`）导致 404 错误。
> 2. **ESLint 警告泛滥**：目前 ESLint 警告上限放宽至 **659 个**，存在大量隐式类型转换和未使用的变量，极易引入线上缺陷。
> 3. **单测/E2E 覆盖率极低**：虽然配置了 Playwright 和 Vitest，但全局覆盖率设为 40% 的极低门槛，且 Store 层测试为 0。

---

## 🛠️ 3. 开发计划 (Development Plan)

开发计划侧重于解决前后端功能联调漏洞以及前端的安全与稳定性优化。

### Phase 1: 前后端契约与路径对齐 (联调对齐)

- **T1.1 路由路径对齐**  
  修复接口冲突：将前端测试用例模块的 API 路径从 `/api/v1/test/cases/` 统一修改为与后端契约一致的 `/api/v1/test-cases/`。
- **T1.2 用户路由规则重构**  
  解决 `/api/v1/users/current` (获取当前用户) 与 `/api/v1/users/{id}` (通过ID查询用户) 在后端的通配拦截冲突，确保前端能够正确解析当前登录态。
- **T1.3 移除前端 `code === 0` 兼容**  
  修改前端 `src/utils/request.ts` 拦截器，确保彻底摒弃历史遗留的 `code === 0` 判断，完全统一到 `code === 200` 这一唯一成功标示。

### Phase 2: 前端缺失功能与交互模块补齐

- **T2.1 子任务 (Sub-Task) CRUD 集成**  
  在任务管理详情抽屉内，开发并联调子任务的增删改查。对接后端实体的 `SubTask` 控制器。
- **T2.2 测试计划与缺陷 (Bug) 模块集成**  
  开发测试用例列表与执行界面，支持用例生成缺陷并提交。联调实装 `/api/v1/bugs/` 与 `/api/v1/test-plans/` 接口。
- **T2.3 消息队列与 WebSocket 降级**  
  鉴于后端目前尚未实现 RabbitMQ，当前系统设计需支持轮询或通过长连接 WebSocket 进行通知推送。若推送服务不可用，应提供优雅的兜底降级方案。

### Phase 3: 前端安全与稳健性升级

- **T3.1 引入 DOMPurify 防范 XSS 漏洞**  
  在组件 `GenerativeView`、`bug.vue` 和 `AIDraftOverlay` 中，对所有 `v-html` 渲染源数据使用 DOMPurify 进行净化：
  ```ts
  import DOMPurify from 'dompurify'
  const sanitizedHtml = DOMPurify.sanitize(userInputHtml)
  ```
- **T3.2 WebSocket 重连管理机制**  
  提升前端 WebSocket 通信的健壮性，加入带指数避退算法的自动断线重连机制 (Exponential Backoff)。

---

## 🔧 4. 修复计划 (Remedial/Fix Plan)

修复计划侧重于解决后端架构高耦合、包结构杂乱以及全域测试覆盖率不足的问题。

### Phase 4: 控制器层解耦与拆分 (Controller Refactoring)

- **T4.1 拆分超大 Controller**  
  - 将 [TaskController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/TaskController.java) (1122行) 拆分为：
    - `TaskQueryController.java` (只读查询、分页、仪表盘概览)
    - `TaskActionController.java` (状态流转、编辑、指派)
    - `TaskTimeTrackingController.java` (时间追踪专属端点)
  - 将 [DocumentController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/DocumentController.java) (1016行) 拆分为：
    - `DocumentQueryController.java` (文档树查询、多版本历史)
    - `DocumentActionController.java` (文档操作、预览、回收站)
    - `DocumentCommentController.java` (文档评论端点)
- **T4.2 消除直接 Mapper 注入与跨层依赖**  
  - 从 `DocumentController` 中移除 `CommentMapper`，创建新的 `IDocumentCommentService` 接口与 `DocumentCommentServiceImpl` 实现类。
  - 将数据库操作与实体组装逻辑下沉至 `DocumentCommentServiceImpl`，控制器只依赖接口，确保干净的三层架构。
- **T4.3 控制器到服务实现解耦**  
  - 修改 `TaskController` 及拆分出来的子控制器，将所有直接引入的具体实现类改为注入对应的接口类 (例如 `ITaskService` 等)。

### Phase 5: 包结构重整与命名规范化

- **T5.1 统一服务包命名空间**  
  - 将嵌套在 `service/service/impl/` 目录下的 9 个实现类剪切移动至根部的 `service/impl/`。
  - 将 `service/service/` 下的接口移动至 `service/` 根目录。
  - 更新全项目对应的 `import` 引用，消除冗余层级。
- **T5.2 修正接口前缀**  
  - 将类 `NotificationSendService` 重命名为 `NotificationSendServiceImpl`。
  - 提取并创建 `INotificationSendService` 接口，全项目使用接口注入。

### Phase 6: 测试覆盖与规范治理 (Quality & Coverage Gates)

- **T6.1 新增控制器单元/集成测试**  
  - 重点补充 `TaskControllerTest` 和 `TestCaseControllerTest`，覆盖核心增删改查场景。
- **T6.2 新增核心服务实现单测**  
  - 补齐 `DashboardServiceImplTest` (校验指标聚合精度) 与 `RoleServiceImplTest`。
- **T6.3 前端 ESLint 警告消减**  
  - 分阶段修复前端 659 个 ESLint 警告。将 `package.json` 中的限制目标逐步收紧 (659 -> 300 -> 100 -> 0)。

---

## 🧪 5. 验证方案 (Verification Scheme)

为保障开发与修复成果的可追溯和防回归，建立以下四维验证矩阵：

### 5.1 单元测试验证 (Unit Tier)

- **后端验证**：  
  在开发修改完成后，必须执行 Maven 单元测试，确保全量通过：
  ```bash
  mvn clean test
  ```
- **前端验证**：  
  运行前端 Vitest 套件，要求单测通过率 100%，且将全局覆盖率阈值从 40% 逐步提升至 60%：
  ```bash
  npm run test:unit
  ```

### 5.2 集成测试验证 (Integration Tier)

- **后端集成验证**：  
  利用 `integration` Profile 触发全部隔离测试（如多租户安全拦截器、权限判定等）：
  ```bash
  mvn clean verify -P integration
  ```
  要求跳过的测试数量降为 0。

### 5.3 契约与 E2E 验证 (Contract & End-to-End)

- **契约一致性验证**：  
  运行 `FrontendApiContractTest` 验证控制器拆分后前端 API 定义与后端暴露的端点 100% 匹配。
- **E2E 链路验证**：  
  开启前后端服务，运行 Playwright 验证登录、任务看板拖拽、文档编辑、变更申请审批的核心生命周期流：
  ```bash
  npm run test:e2e
  ```

### 5.4 静态代码与架构规范门禁 (Static Quality Gates)

- **PMD 控制器度量**：  
  运行 PMD 静态分析。拆分后的子控制器类其 `CouplingBetweenObjects`（对象耦合度）必须降至 15 以下，且单个文件行数不得超过 400 行。
- **Checkstyle 风格审计**：  
  后端代码需 100% 通过项目统一 Checkstyle 规则库：
  ```bash
  mvn checkstyle:check
  ```
- **前端严格 Lint**：  
  运行以下命令，确保 ESLint 零警告退出：
  ```bash
  npm run lint:strict
  ```
