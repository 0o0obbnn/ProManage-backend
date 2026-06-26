---
kind: 工作
status: 进行中
updated: 2026-06-05
---

# Design Spec: ProManage Backend Controller Refactoring & Package Cleanup (Stage 4)

*   **Date**: 2026-06-05
*   **Version**: 1.0.0
*   **Status**: Approved
*   **Scope**: ProManage Backend (promanage-backend)

---

## 1. Context and Goals

Over time, several controllers and packages in the ProManage backend developed high coupling, violated the three-tier architecture, and exceeded the file size limits. This design spec outlines the refactoring executed in Stage 4 to resolve these issues.

The goals of Stage 4 are:
1.  **Refactor and Split Large Controllers**:
    *   Split `TaskController` (1,122 lines) into `TaskQueryController`, `TaskActionController`, and `TaskTimeTrackingController`.
    *   Split `DocumentController` (1,016 lines) into `DocumentQueryController`, `DocumentActionController`, and `DocumentCommentController`.
2.  **Eliminate Direct Mapper Injections**:
    *   Remove `CommentMapper` from the controller layer and encapsulate it inside a clean `IDocumentCommentService` and `DocumentCommentServiceImpl` pattern.
3.  **Controller-to-Service Decoupling**:
    *   Ensure all controllers inject and rely on service interfaces (e.g., `ITaskService`) rather than concrete implementation classes (e.g., `TaskServiceImpl`).
4.  **Reorganize Package Structure**:
    *   Move interfaces from `com.promanage.service.service` to the root `com.promanage.service` package.
    *   Move implementation classes from `com.promanage.service.service.impl` to `com.promanage.service.impl`.
5.  **Rename and Extract Service Interface**:
    *   Rename `NotificationSendService` to `NotificationSendServiceImpl` and extract the `INotificationSendService` interface.

---

## 2. Detailed Restructuring Design

### 2.1 Controller Splits

#### Task Controller
*   **TaskQueryController**: Focuses on read-only queries, pagination, search, and dashboard overview endpoints.
*   **TaskActionController**: Focuses on task creation, editing, deletion, state transitions, assignments, and activities.
*   **TaskTimeTrackingController**: Dedicated to time tracking log operations.

#### Document Controller
*   **DocumentQueryController**: Handles document tree structure queries, multiversion history, and details.
*   **DocumentActionController**: Handles document creation, updates, deletes, previews, and folder management.
*   **DocumentCommentController**: Handles document comment creation and deletion.

### 2.2 Comment Mapper Encapsulation
*   Created `IDocumentCommentService` containing:
    *   `Comment addComment(Long documentId, String content, Long userId)`
    *   `Comment getCommentById(Long commentId)`
    *   `void deleteComment(Long commentId)`
*   Implemented `DocumentCommentServiceImpl` to encapsulate the direct calls to `CommentMapper` and perform business validations.
*   Controllers only inject and call `IDocumentCommentService`.

### 2.3 Package Relocation
*   Relocated all interfaces under `com.promanage.service.service.*` up one level to `com.promanage.service.*`.
*   Relocated all implementations under `com.promanage.service.service.impl.*` up one level to `com.promanage.service.impl.*`.
*   Fixed all import references throughout the multi-module project.
