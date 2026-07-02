package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.result.PageResult;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IInboxService;
import com.promanage.service.IPermissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import java.util.Objects;
import java.util.stream.Collectors;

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
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String assignee) {
        Long userId = currentUserId();
        return Result.success(inboxService.listInboxItems(userId, page, pageSize, type, status, priority, assignee));
    }

    @GetMapping("/items/{itemId}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "收件箱条目详情")
    public Result<Map<String, Object>> getInboxItemDetail(@PathVariable Long itemId) {
        Long userId = currentUserId();
        return Result.success(inboxService.getInboxItemDetail(userId, itemId));
    }

    @PostMapping("/items/read")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量标记已读")
    public Result<Map<String, Object>> batchMarkInboxItemsRead(@RequestBody(required = false) Map<String, Object> payload) {
        Long userId = currentUserId();
        IInboxService.BatchActionResult result = inboxService.batchMarkRead(userId, extractItemIds(payload));
        return Result.success(Map.of("success", result.isSuccess(), "affectedCount", result.getAffectedCount()));
    }

    @PostMapping("/items/claim")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量认领")
    public Result<Map<String, Object>> batchClaimInboxItems(@RequestBody(required = false) Map<String, Object> payload) {
        Long userId = currentUserId();
        IInboxService.BatchActionResult result = inboxService.batchClaim(userId, extractItemIds(payload));
        return Result.success(Map.of("success", result.isSuccess(), "affectedCount", result.getAffectedCount()));
    }

    @PostMapping("/items/archive")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "批量归档")
    public Result<Map<String, Object>> batchArchiveInboxItems(@RequestBody(required = false) Map<String, Object> payload) {
        Long userId = currentUserId();
        IInboxService.BatchActionResult result = inboxService.batchArchive(userId, extractItemIds(payload));
        return Result.success(Map.of("success", result.isSuccess(), "affectedCount", result.getAffectedCount()));
    }

    @GetMapping("/approvals")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批队列")
    public Result<PageResult<Map<String, Object>>> getInboxApprovals(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "20") Integer pageSize,
            @RequestParam(required = false) String riskLevel) {
        Long userId = currentUserId();
        return Result.success(inboxService.listApprovals(userId, page, pageSize, riskLevel));
    }

    @PostMapping("/approvals/{approvalId}/approve")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批通过")
    public Result<Map<String, Object>> approveInboxItem(@PathVariable Long approvalId,
                                                         @RequestBody(required = false) Map<String, Object> payload) {
        Long userId = currentUserId();
        if (!permissionService.canApproveChangeRequest(userId, approvalId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限审批此变更请求");
        }
        String comment = payload == null ? null : String.valueOf(payload.get("comment"));
        boolean success = inboxService.approve(userId, approvalId, comment);
        return Result.success(Map.of("success", success));
    }

    @PostMapping("/approvals/{approvalId}/reject")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批拒绝")
    public Result<Map<String, Object>> rejectInboxItem(@PathVariable Long approvalId,
                                                        @RequestBody(required = false) Map<String, Object> payload) {
        Long userId = currentUserId();
        if (!permissionService.canApproveChangeRequest(userId, approvalId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限审批此变更请求");
        }
        String comment = payload == null ? null : String.valueOf(payload.get("comment"));
        boolean success = inboxService.reject(userId, approvalId, comment);
        return Result.success(Map.of("success", success));
    }

    @PostMapping("/approvals/{approvalId}/reassign")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "审批转交")
    public Result<Map<String, Object>> reassignInboxItem(@PathVariable Long approvalId,
                                                          @RequestBody(required = false) Map<String, Object> payload) {
        Long userId = currentUserId();
        // 仅当前审批人（inboxService.reassign 内部校验 reviewerId == userId）或项目管理员可转交
        if (!permissionService.canApproveChangeRequest(userId, approvalId)
                && !permissionService.canAccessChangeRequest(userId, approvalId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "没有权限转交此审批");
        }
        Long targetAssigneeId = payload == null ? null : toLong(payload.get("targetAssigneeId"));
        String comment = payload == null ? null : String.valueOf(payload.get("comment"));
        boolean success = inboxService.reassign(userId, approvalId, targetAssigneeId, comment);
        return Result.success(Map.of("success", success));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }

    @SuppressWarnings("unchecked")
    private List<Long> extractItemIds(Map<String, Object> payload) {
        if (payload == null) {
            return List.of();
        }
        Object itemIds = payload.get("itemIds");
        if (!(itemIds instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(this::toLong).filter(Objects::nonNull).collect(Collectors.toList());
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
