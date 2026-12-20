package com.promanage.api.controller;

import com.promanage.api.dto.request.BatchInboxItemRequest;
import com.promanage.api.dto.request.InboxApprovalCommentRequest;
import com.promanage.api.dto.request.InboxReassignRequest;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IInboxService;
import com.promanage.service.IPermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inbox")
@RequiredArgsConstructor
@Tag(name = "协作收件箱", description = "协作收件箱与审批队列接口")
public class InboxController {

    private final IInboxService inboxService;
    private final IPermissionService permissionService;

    @GetMapping("/items")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "收件箱条目列表")
    public Result<PageResult<Map<String, Object>>> getInboxItems(
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer pageSize,
            @RequestParam(required = false) final String type,
            @RequestParam(required = false) final String status,
            @RequestParam(required = false) final String priority,
            @RequestParam(required = false) final String assignee) {
        final Long userId = currentUserId();
        return Result.success(inboxService.listInboxItems(userId, page, pageSize, type, status, priority, assignee));
    }

    @GetMapping("/items/{itemId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "收件箱条目详情")
    public Result<Map<String, Object>> getInboxItemDetail(@PathVariable final Long itemId) {
        final Long userId = currentUserId();
        return Result.success(inboxService.getInboxItemDetail(userId, itemId));
    }

    @PostMapping("/items/read")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量标记已读")
    public Result<Map<String, Object>> batchMarkInboxItemsRead(@Valid @RequestBody(required = false) final BatchInboxItemRequest request) {
        final Long userId = currentUserId();
        final List<Long> itemIds = request == null || request.getItemIds() == null ? List.of() : request.getItemIds();
        final IInboxService.BatchActionResult result = inboxService.batchMarkRead(userId, itemIds);
        return Result.success(Map.of("success", result.isSuccess(), "affectedCount", result.getAffectedCount()));
    }

    @PostMapping("/items/claim")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量认领")
    public Result<Map<String, Object>> batchClaimInboxItems(@RequestBody(required = false) final BatchInboxItemRequest request) {
        final Long userId = currentUserId();
        final List<Long> itemIds = request == null || request.getItemIds() == null ? List.of() : request.getItemIds();
        final IInboxService.BatchActionResult result = inboxService.batchClaim(userId, itemIds);
        return Result.success(Map.of("success", result.isSuccess(), "affectedCount", result.getAffectedCount()));
    }

    @PostMapping("/items/archive")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量归档")
    public Result<Map<String, Object>> batchArchiveInboxItems(@RequestBody(required = false) final BatchInboxItemRequest request) {
        final Long userId = currentUserId();
        final List<Long> itemIds = request == null || request.getItemIds() == null ? List.of() : request.getItemIds();
        final IInboxService.BatchActionResult result = inboxService.batchArchive(userId, itemIds);
        return Result.success(Map.of("success", result.isSuccess(), "affectedCount", result.getAffectedCount()));
    }

    @GetMapping("/approvals")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批队列")
    public Result<PageResult<Map<String, Object>>> getInboxApprovals(
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer pageSize,
            @RequestParam(required = false) final String riskLevel) {
        final Long userId = currentUserId();
        return Result.success(inboxService.listApprovals(userId, page, pageSize, riskLevel));
    }

    @PostMapping("/approvals/{approvalId}/approve")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批通过")
    public Result<Map<String, Object>> approveInboxItem(@PathVariable final Long approvalId,
                                                         @RequestBody(required = false) final InboxApprovalCommentRequest request) {
        final Long userId = currentUserId();
        if (!permissionService.canApproveChangeRequest(userId, approvalId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限审批此变更请求");
        }
        final String comment = request == null ? null : request.getComment();
        final boolean success = inboxService.approve(userId, approvalId, comment);
        return Result.success(Map.of("success", success));
    }

    @PostMapping("/approvals/{approvalId}/reject")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批拒绝")
    public Result<Map<String, Object>> rejectInboxItem(@PathVariable final Long approvalId,
                                                        @RequestBody(required = false) final InboxApprovalCommentRequest request) {
        final Long userId = currentUserId();
        if (!permissionService.canApproveChangeRequest(userId, approvalId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限审批此变更请求");
        }
        final String comment = request == null ? null : request.getComment();
        final boolean success = inboxService.reject(userId, approvalId, comment);
        return Result.success(Map.of("success", success));
    }

    @PostMapping("/approvals/{approvalId}/reassign")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批转交")
    public Result<Map<String, Object>> reassignInboxItem(@PathVariable final Long approvalId,
                                                          @RequestBody(required = false) final InboxReassignRequest request) {
        final Long userId = currentUserId();
        // 仅当前审批人（inboxService.reassign 内部校验 reviewerId == userId）或项目管理员可转交
        if (!permissionService.canApproveChangeRequest(userId, approvalId)
                && !permissionService.canAccessChangeRequest(userId, approvalId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限转交此审批");
        }
        final Long targetAssigneeId = request == null ? null : request.getTargetAssigneeId();
        final String comment = request == null ? null : request.getComment();
        final boolean success = inboxService.reassign(userId, approvalId, targetAssigneeId, comment);
        return Result.success(Map.of("success", success));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }
}
