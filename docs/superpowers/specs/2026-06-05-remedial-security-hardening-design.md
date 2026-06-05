# 权限加固与文档一致性修复设计规约 (Remedial Security Hardening Design Spec)

*   **创建日期**：2026-06-05
*   **状态**：已批准 (Approved)
*   **目标**：彻底修复文档版本自动创建、任务附件读写、文档评论读写的越权（BOLA）安全缺口，并解决前端文档中的 AI 架构路径漂移问题。

---

## 1. 业务场景与权限边界定义

| 功能模块 | 目标操作 | 校验角色限制 | 预期安全阻断结果 |
| :--- | :--- | :--- | :--- |
| **文档版本** | 自动创建版本 | 对该文档具有更新权限 (创建者或项目管理员或写分享权限) | 非项目成员且未获得写分享权限的用户请求时，阻断并返回 403 |
| **任务附件** | 查询附件列表 | 对该任务有访问权限 (指派人/创建者/项目成员/项目所有者) | 非项目成员且非指派/创建人请求时，阻断并返回 403 |
| **任务附件** | 新增附件 | 对该任务有访问权限 (指派人/创建者/项目成员/项目所有者) | 非项目成员且非指派/创建人请求时，阻断并返回 403 |
| **文档评论** | 发表新评论 | 对该文档有访问权限 (项目成员或读/写分享权限) | 无法访问文档的外部用户请求时，阻断并返回 403 |
| **文档评论** | 删除评论 | 该评论的作者，或者对应文档所在项目的管理员 | 普通成员删除他人评论或外部非项目管理员请求时，阻断并返回 403 |

---

## 2. 详细设计与代码改动规划

### 2.1 后端权限防线实现

#### A. 文档版本自动创建越权修复
*   **服务实现**：
    *   在 [DocumentVersionServiceImpl.java](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/impl/DocumentVersionServiceImpl.java) 中的 `autoCreateVersion(Long documentId, String changeLog, Long creatorId)` 方法最前端：
        调用本地私有方法 `validateDocumentUpdateAccess(documentId, creatorId)` 进行更新权限校验。
*   **控制器层**：
    *   [DocumentActionController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/DocumentActionController.java) 的 `POST /documents/{documentId}/versions` 保持对登录用户的限制，由 Service 层的 `validateDocumentUpdateAccess` 进行底层硬鉴权。

#### B. 任务附件读取/新增越权修复
*   **服务层接口扩展**：
    *   在 [ITaskService.java](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/ITaskService.java) 中声明带有 `userId` 的重载方法：
        `List<TaskAttachment> listTaskAttachments(Long taskId, Long userId);`
*   **服务层实现**：
    *   在 [TaskServiceImpl.java](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/impl/TaskServiceImpl.java) 中实现该重载方法，第一步调用 `validateTaskAccess(taskId, userId)` 校验，然后转发给原单参数的 `listTaskAttachments(taskId)` 方法。
    *   在 `addTaskAttachment(TaskAttachment attachment)` 方法中，插入数据库前增加调用：`validateTaskAccess(attachment.getTaskId(), attachment.getCreatorId())`。
*   **控制器层**：
    *   在 [TaskQueryController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/TaskQueryController.java) 的 `getTaskAttachments` 接口（`GET /tasks/{taskId}/attachments`）：
        1. 注解改为 `@PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('ADMIN')")`。
        2. 方法中通过 `SecurityUtils.getCurrentUserId()` 提取 `userId`，然后调用重载的 `taskService.listTaskAttachments(taskId, userId)`。
    *   在 [TaskActionController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/TaskActionController.java) 的 `addTaskAttachment` 接口（`POST /tasks/{taskId}/attachments`）：
        1. 注解改为 `@PreAuthorize("@permissionService.canAccessTask(authentication.principal.id, #taskId) or hasRole('ADMIN')")`。

#### C. 文档评论越权修复
*   **服务层接口定义**：
    *   [IDocumentCommentService.java](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/IDocumentCommentService.java) 将 `deleteComment` 方法的签名修改为：
        `void deleteComment(Long commentId, Long userId);`
*   **服务层实现**：
    *   在 [DocumentCommentServiceImpl.java](file:///Users/liuyibin/project/promanage-backend/promanage-service/src/main/java/com/promanage/service/impl/DocumentCommentServiceImpl.java) 中：
        1. 注入 `DocumentPermissionService` 和 `DocumentMapper`。
        2. `addComment(Long documentId, String content, Long userId)` 方法：在最开始调用 `documentPermissionService.validateDocumentAccess(documentId, userId)`。
        3. `deleteComment(Long commentId, Long userId)` 方法实现逻辑：
            *   查询 `Comment comment = commentMapper.selectById(commentId)`。如果为空，抛出 `ResultCode.NOT_FOUND` "评论不存在"。
            *   若评论类型为 `DOCUMENT`：
                *   提取 `documentId = comment.getEntityId()`。
                *   验证当前用户对文档的访问权限：`documentPermissionService.validateDocumentAccess(documentId, userId)`。
                *   查询该文档 `Document document = documentMapper.selectById(documentId)`。如果不存在，抛出 `ResultCode.NOT_FOUND`。
                *   校验用户身份：必须为 **评论作者** (`userId.equals(comment.getAuthorId())`) 或 **该项目管理员** (`documentPermissionService.hasProjectAdminPermission(document.getProjectId(), userId)`)。若两者都不满足，则抛出 `ResultCode.FORBIDDEN` "无权删除此评论" 异常。
            *   非 `DOCUMENT` 类型的评论（防御性代码）：只允许评论作者删除。
*   **控制器层**：
    *   在 [DocumentCommentController.java](file:///Users/liuyibin/project/promanage-backend/promanage-api/src/main/java/com/promanage/api/controller/DocumentCommentController.java) 中：
        *   `deleteDocumentComment` 调用 `documentCommentService.deleteComment(commentId, currentUserId)`，将当前登录用户 ID 传入。

---

## 3. 单元测试设计

我们将补全并编写对应的单元测试来验证上述加固行为：

### 3.1 DocumentVersion 自动创建测试
*   类名：`DocumentVersionServiceImplTest.java` (或新增)
*   测试项：
    *   `testAutoCreateVersion_Success`: 拥有写权限的用户（文档创建者）自动生成版本成功。
    *   `testAutoCreateVersion_Forbidden`: 外部非项目成员用户试图自动生成版本，抛出 `BusinessException(FORBIDDEN)`。

### 3.2 TaskAttachment 测试
*   类名：`TaskServiceImplTest.java`
*   测试项：
    *   `testListTaskAttachments_WithPermission`: 拥有任务访问权限的用户能正常查出附件。
    *   `testListTaskAttachments_Forbidden`: 外部用户查询附件，抛出 `BusinessException` 错误。
    *   `testAddTaskAttachment_WithPermission`: 项目成员能成功添加附件。
    *   `testAddTaskAttachment_Forbidden`: 外部人员添加附件失败，拦截抛出错误。

### 3.3 DocumentComment 测试
*   类名：`DocumentCommentServiceImplTest.java` (或新增)
*   测试项：
    *   `testAddComment_Success`: 有文档访问权限的用户成功评论。
    *   `testAddComment_Forbidden`: 外部没有文档权限的用户评论，拦截。
    *   `testDeleteComment_ByAuthor`: 评论作者本人删除，成功。
    *   `testDeleteComment_ByProjectAdmin`: 尽管不是作者，但作为项目管理员删除评论，成功。
    *   `testDeleteComment_Forbidden`: 普通项目成员尝试删除他人的评论，拦截并抛出 `FORBIDDEN`。

---

## 4. 前端架构文档 AI 路径修复

*   **修改文件**：[总体技术架构.md](file:///Users/liuyibin/project/promanage-frontend/docs/02-%E6%9E%B6%E6%9E%84/%E6%80%BB%E4%BD%93%E6%8A%80%E6%9C%AF%E6%9E%B6%E6%9E%84.md#L108)
*   **替换内容**：
    将指向旧 `AI-Agent架构.md` 的引用，替换为拆分后的新路径：
    - `../../promanage-backend/docs/02-架构/AI-当前实现（启发式规则分析）.md`
    - `../../promanage-backend/docs/02-架构/AI-下阶段LLM引入方案（路线图）.md`
