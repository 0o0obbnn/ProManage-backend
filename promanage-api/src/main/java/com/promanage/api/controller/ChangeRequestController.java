package com.promanage.api.controller;

import com.promanage.api.dto.request.ApproveChangeRequestRequest;
import com.promanage.api.dto.request.CreateChangeRequestRequest;
import com.promanage.api.dto.request.UpdateChangeRequestRequest;
import com.promanage.api.dto.response.ChangeRequestResponse;
import com.promanage.api.dto.response.ChangeRequestImpactResponse;
import com.promanage.api.dto.response.ChangeRequestApprovalResponse;
import com.promanage.service.dto.ChangeRequestTimelineResponse;
import com.promanage.common.result.PageResult;
import com.promanage.common.domain.Result;
import com.promanage.common.enums.ChangeRequestStatus;
import com.promanage.common.enums.Priority;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.ChangeRequest;
import com.promanage.service.entity.ChangeRequestImpact;
import com.promanage.service.entity.ChangeRequestApproval;
import com.promanage.common.entity.User;
import com.promanage.common.annotation.Idempotent;
import com.promanage.service.IChangeRequestService;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 变更请求管理控制器
 * <p>
 * 提供变更请求的创建、查询、更新、删除以及审批管理功能
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-03
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@Tag(name = "变更请求管理", description = "变更请求创建、查询、更新、删除以及审批管理接口")
@RequiredArgsConstructor
public class ChangeRequestController {

    private final IChangeRequestService changeRequestService;
    private final IUserService userService;
    private final com.promanage.service.IPermissionService permissionService;

    /**
     * 获取项目变更请求列表
     *
     * @param projectId 项目ID
     * @param page 页码
     * @param size 每页大小
     * @param status 变更请求状态
     * @param priority 变更请求优先级
     * @param impactLevel 影响程度
     * @param assigneeId 指派人ID
     * @param requesterId 请求人ID
     * @param reviewerId 审核人ID
     * @param keyword 关键词搜索（标题、描述）
     * @param tags 标签
     * @return 变更请求列表
     */
    @GetMapping("/projects/{projectId}/change-requests")
    @PreAuthorize("hasAnyAuthority('change:list','change:view')")
    @Operation(summary = "获取变更请求列表", description = "获取项目的变更请求列表")
    public Result<PageResult<ChangeRequestResponse>> getChangeRequests(
            @PathVariable final Long projectId,
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer size,
            @RequestParam(required = false) final String status,
            @RequestParam(required = false) final Integer priority,
            @RequestParam(required = false) final String impactLevel,
            @RequestParam(required = false) final Long assigneeId,
            @RequestParam(required = false) final Long requesterId,
            @RequestParam(required = false) final Long reviewerId,
            @RequestParam(required = false) final String keyword,
            @RequestParam(required = false) final String tags) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取变更请求列表请求, projectId={}, userId={}, page={}, size={}, status={}, priority={}, impactLevel={}, assigneeId={}, requesterId={}, reviewerId={}, keyword={}, tags={}",
                projectId, userId, page, size, status, priority, impactLevel, assigneeId, requesterId, reviewerId, keyword, tags);

        // 检查权限
        if (!changeRequestService.hasChangeRequestViewPermission(projectId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此项目的变更请求");
        }

        final PageResult<ChangeRequest> changeRequestPage = changeRequestService.listChangeRequests(
                projectId, page, size, status, priority, impactLevel, assigneeId, requesterId, reviewerId, keyword, tags);

        final List<ChangeRequestResponse> changeRequestResponses = changeRequestPage.getList().stream()
                .map(this::convertToChangeRequestResponse)
                .collect(Collectors.toList());

        final PageResult<ChangeRequestResponse> response = PageResult.of(
                changeRequestResponses,
                changeRequestPage.getTotal(),
                changeRequestPage.getPage(),
                changeRequestPage.getPageSize()
        );

        log.info("获取变更请求列表成功, projectId={}, total={}", projectId, response.getTotal());
        return Result.success(response);
    }

    /**
     * 创建变更请求
     *
     * @param projectId 项目ID
     * @param request 创建变更请求请求
     * @return 创建的变更请求信息
     */
    @PostMapping("/projects/{projectId}/change-requests")
    @Idempotent
    @PreAuthorize("hasAuthority('change:create')")
    @Operation(summary = "创建变更请求", description = "创建新的变更请求")
    public Result<ChangeRequestResponse> createChangeRequest(
            @PathVariable final Long projectId,
            @Valid @RequestBody final CreateChangeRequestRequest request) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("创建变更请求请求, projectId={}, userId={}, title={}", projectId, userId, request.getTitle());

        // 检查权限（项目成员即可创建；原先误将 projectId 当 changeRequestId 传入
        // hasChangeRequestPermission(changeRequestId, userId)，导致任何项目都无法创建变更——2026-11-20 联调实弹暴露）
        if (!permissionService.isProjectMember(userId, projectId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限在此项目中创建变更请求");
        }

        final ChangeRequest changeRequest = new ChangeRequest();
        changeRequest.setTitle(request.getTitle());
        changeRequest.setDescription(request.getDescription());
        changeRequest.setReason(request.getReason());
        changeRequest.setStatus("DRAFT"); // 默认状态：草稿
        changeRequest.setPriority(request.getPriority() != null ? request.getPriority().getCode() : null);
        changeRequest.setImpactLevel(request.getImpactLevel());
        changeRequest.setRequesterId(userId);
        changeRequest.setAssigneeId(request.getAssigneeId());
        changeRequest.setReviewerId(request.getReviewerId());
        changeRequest.setEstimatedEffort(request.getEstimatedEffort());
        changeRequest.setImplementationDate(request.getImplementationDate());
        changeRequest.setTags(request.getTags());
        changeRequest.setRollbackPlan(request.getRollbackPlan());
        changeRequest.setTestStrategy(request.getTestStrategy());
        changeRequest.setImpactAnalysis(request.getImpactAnalysis());
        changeRequest.setChangeType(request.getChangeType());
        changeRequest.setProjectId(projectId);

        final Long changeRequestId = changeRequestService.createChangeRequest(changeRequest);

        final ChangeRequest createdChangeRequest = changeRequestService.getChangeRequestById(changeRequestId);
        final ChangeRequestResponse response = convertToChangeRequestResponse(createdChangeRequest);

        log.info("变更请求创建成功, changeRequestId={}, title={}", changeRequestId, request.getTitle());
        return Result.success(response);
    }

    /**
     * 获取变更请求详情
     *
     * @param changeRequestId 变更请求ID
     * @return 变更请求详情
     */
    @GetMapping("/change-requests/{changeRequestId}")
    @PreAuthorize("hasAuthority('change:view')")
    @Operation(summary = "获取变更请求详情", description = "获取变更请求的详细信息")
    public Result<ChangeRequestResponse> getChangeRequest(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取变更请求详情请求, changeRequestId={}, userId={}", changeRequestId, userId);

        // 检查权限
        if (!changeRequestService.hasChangeRequestViewPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此变更请求");
        }

        final ChangeRequest changeRequest = changeRequestService.getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        final ChangeRequestResponse response = convertToChangeRequestResponse(changeRequest);

        log.info("获取变更请求详情成功, changeRequestId={}", changeRequestId);
        return Result.success(response);
    }

    /**
     * 更新变更请求
     *
     * @param changeRequestId 变更请求ID
     * @param request 更新变更请求请求
     * @return 更新后的变更请求信息
     */
    @PutMapping("/change-requests/{changeRequestId}")
    @PreAuthorize("hasAuthority('change:update')")
    @Operation(summary = "更新变更请求", description = "更新变更请求信息")
    public Result<ChangeRequestResponse> updateChangeRequest(
            @PathVariable final Long changeRequestId,
            @Valid @RequestBody final UpdateChangeRequestRequest request) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("更新变更请求请求, changeRequestId={}, userId={}", changeRequestId, userId);

        // 检查权限
        if (!changeRequestService.hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限编辑此变更请求");
        }

        final ChangeRequest changeRequest = changeRequestService.getChangeRequestById(changeRequestId);
        if (changeRequest == null) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.DATA_NOT_FOUND, "变更请求不存在");
        }

        // 只能编辑草稿状态的变更请求
        if (!"DRAFT".equals(changeRequest.getStatus())) {
            throw new BusinessException(ResultCode.INVALID_STATUS, "只能编辑草稿状态的变更请求");
        }

        // 更新变更请求信息
        if (request.getTitle() != null) {
            changeRequest.setTitle(request.getTitle());
        }
        if (request.getDescription() != null) {
            changeRequest.setDescription(request.getDescription());
        }
        if (request.getReason() != null) {
            changeRequest.setReason(request.getReason());
        }
        if (request.getPriority() != null) {
            changeRequest.setPriority(request.getPriority().getCode());
        }
        if (request.getImpactLevel() != null) {
            changeRequest.setImpactLevel(request.getImpactLevel());
        }
        if (request.getAssigneeId() != null) {
            changeRequest.setAssigneeId(request.getAssigneeId());
        }
        if (request.getReviewerId() != null) {
            changeRequest.setReviewerId(request.getReviewerId());
        }
        if (request.getEstimatedEffort() != null) {
            changeRequest.setEstimatedEffort(request.getEstimatedEffort());
        }
        if (request.getActualEffort() != null) {
            changeRequest.setActualEffort(request.getActualEffort());
        }
        if (request.getImplementationDate() != null) {
            changeRequest.setImplementationDate(request.getImplementationDate());
        }
        if (request.getTags() != null) {
            changeRequest.setTags(request.getTags());
        }
        if (request.getRollbackPlan() != null) {
            changeRequest.setRollbackPlan(request.getRollbackPlan());
        }
        if (request.getTestStrategy() != null) {
            changeRequest.setTestStrategy(request.getTestStrategy());
        }
        if (request.getImpactAnalysis() != null) {
            changeRequest.setImpactAnalysis(request.getImpactAnalysis());
        }
        if (request.getChangeType() != null) {
            changeRequest.setChangeType(request.getChangeType());
        }

        changeRequestService.updateChangeRequest(changeRequest);

        final ChangeRequest updatedChangeRequest = changeRequestService.getChangeRequestById(changeRequestId);
        final ChangeRequestResponse response = convertToChangeRequestResponse(updatedChangeRequest);

        log.info("更新变更请求成功, changeRequestId={}", changeRequestId);
        return Result.success(response);
    }

    @GetMapping("/change-requests")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "全局变更列表（兼容路径）")
    public Result<PageResult<ChangeRequestResponse>> getChangeRequestsByCurrentUser(
            @RequestParam(defaultValue = "1") final Integer page,
            @RequestParam(defaultValue = "20") final Integer pageSize,
            @RequestParam(required = false) final String status) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        final PageResult<ChangeRequest> changeRequestPage = changeRequestService.listChangeRequestsByUser(userId, page, pageSize, status);
        final List<ChangeRequestResponse> changeRequestResponses = changeRequestPage.getList().stream()
                .map(this::convertToChangeRequestResponse)
                .collect(Collectors.toList());

        final PageResult<ChangeRequestResponse> response = PageResult.of(
                changeRequestResponses,
                changeRequestPage.getTotal(),
                changeRequestPage.getPage(),
                changeRequestPage.getPageSize()
        );
        return Result.success(response);
    }

    @GetMapping("/change-requests/statistics")
    @PreAuthorize("hasAuthority('change:view')")
    @Operation(summary = "变更统计（兼容路径）")
    public Result<Map<String, Object>> getChangeRequestStatistics(
            @RequestParam(required = false) final Long projectId) {
        if (projectId != null) {
            final IChangeRequestService.ChangeRequestStatistics stats = changeRequestService.getChangeRequestStatistics(projectId);
            return Result.success(toCompatibleStats(stats));
        }

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        final PageResult<ChangeRequest> changeRequestPage = changeRequestService.listChangeRequestsByUser(userId, 1, 500, null);
        final List<ChangeRequest> list = changeRequestPage.getList();
        final int draft = (int) list.stream().filter(change -> "DRAFT".equals(change.getStatus())).count();
        final int underReview = (int) list.stream().filter(change -> "UNDER_REVIEW".equals(change.getStatus())).count();
        final int approved = (int) list.stream().filter(change -> "APPROVED".equals(change.getStatus())).count();
        final int rejected = (int) list.stream().filter(change -> "REJECTED".equals(change.getStatus())).count();

        final Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", list.size());
        stats.put("draft", draft);
        stats.put("underReview", underReview);
        stats.put("approved", approved);
        stats.put("rejected", rejected);
        return Result.success(stats);
    }

    @PostMapping("/change-requests/{changeRequestId}/implement")
    @PreAuthorize("hasAuthority('change:update')")
    @Operation(summary = "变更实施（兼容路径）")
    public Result<Map<String, Object>> implementChangeRequest(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        if (!permissionService.canAccessChangeRequest(userId, changeRequestId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限操作此变更请求");
        }
        changeRequestService.implementChangeRequest(changeRequestId, userId);
        return Result.success(Map.of("id", changeRequestId, "status", ChangeRequestStatus.IMPLEMENTED.getCode()));
    }

    @PostMapping("/change-requests/{changeRequestId}/complete")
    @PreAuthorize("hasAuthority('change:update')")
    @Operation(summary = "变更完成（兼容路径）")
    public Result<Map<String, Object>> completeChangeRequest(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));
        if (!permissionService.canAccessChangeRequest(userId, changeRequestId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限操作此变更请求");
        }
        changeRequestService.closeChangeRequest(changeRequestId, userId);
        return Result.success(Map.of("id", changeRequestId, "status", ChangeRequestStatus.CLOSED.getCode()));
    }

    /**
     * 提交变更请求
     *
     * @param changeRequestId 变更请求ID
     * @return 操作结果
     */
    @PostMapping("/change-requests/{changeRequestId}/submit")
    @PreAuthorize("hasAuthority('change:update')")
    @Operation(summary = "提交变更请求", description = "将草稿状态的变更请求提交审批")
    public Result<Void> submitChangeRequest(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("提交变更请求请求, changeRequestId={}, userId={}", changeRequestId, userId);

        // 检查权限
        if (!changeRequestService.hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限提交此变更请求");
        }

        changeRequestService.submitChangeRequest(changeRequestId, userId);

        log.info("提交变更请求成功, changeRequestId={}", changeRequestId);
        return Result.success();
    }

    /**
     * 重新打开变更请求（REJECTED/CLOSED → DRAFT）
     *
     * @param changeRequestId 变更请求ID
     * @return 操作结果
     */
    @PostMapping("/change-requests/{changeRequestId}/reopen")
    @PreAuthorize("hasAuthority('change:update')")
    @Operation(summary = "重新打开变更请求", description = "将已驳回或已关闭的变更请求退回草稿状态")
    public Result<Void> reopenChangeRequest(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("重新打开变更请求, changeRequestId={}, userId={}", changeRequestId, userId);

        if (!changeRequestService.hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限重新打开此变更请求");
        }

        changeRequestService.reopenChangeRequest(changeRequestId, userId);

        log.info("重新打开变更请求成功, changeRequestId={}", changeRequestId);
        return Result.success();
    }

    /**
     * 取消变更请求（DRAFT/SUBMITTED/UNDER_REVIEW → CANCELLED）
     *
     * @param changeRequestId 变更请求ID
     * @return 操作结果
     */
    @PostMapping("/change-requests/{changeRequestId}/cancel")
    @PreAuthorize("hasAuthority('change:update')")
    @Operation(summary = "取消变更请求", description = "将草稿、已提交或审批中的变更请求置为已取消")
    public Result<Void> cancelChangeRequest(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("取消变更请求请求, changeRequestId={}, userId={}", changeRequestId, userId);

        if (!changeRequestService.hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限取消此变更请求");
        }

        changeRequestService.cancelChangeRequest(changeRequestId, userId);

        log.info("取消变更请求成功, changeRequestId={}", changeRequestId);
        return Result.success();
    }

    /**
     * 审批变更请求
     *
     * @param changeRequestId 变更请求ID
     * @param request 审批请求
     * @return 操作结果
     */
    @PostMapping("/change-requests/{changeRequestId}/approve")
    @Idempotent
    @PreAuthorize("hasAuthority('change:approve')")
    @Operation(summary = "审批变更请求", description = "审批或拒绝变更请求")
    public Result<Void> approveChangeRequest(
            @PathVariable final Long changeRequestId,
            @Valid @RequestBody final ApproveChangeRequestRequest request) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("审批变更请求请求, changeRequestId={}, userId={}, decision={}", changeRequestId, userId, request.getDecision());

        // 检查权限
        if (!changeRequestService.canApproveChangeRequest(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限审批此变更请求");
        }

        changeRequestService.approveChangeRequest(changeRequestId, request.getDecision(), request.getComments(), userId);

        log.info("审批变更请求成功, changeRequestId={}, decision={}", changeRequestId, request.getDecision());
        return Result.success();
    }

    /**
     * 获取变更请求影响分析结果
     *
     * @param changeRequestId 变更请求ID
     * @return 影响分析结果列表
     */
    @GetMapping("/change-requests/{changeRequestId}/impact-analysis")
    @PreAuthorize("hasAuthority('change:view')")
    @Operation(summary = "获取影响分析", description = "获取变更请求的影响分析结果")
    public Result<List<ChangeRequestImpactResponse>> getChangeRequestImpactAnalysis(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取变更请求影响分析请求, changeRequestId={}, userId={}", changeRequestId, userId);

        // 检查权限
        if (!changeRequestService.hasChangeRequestViewPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此变更请求的影响分析");
        }

        final List<ChangeRequestImpact> impacts = changeRequestService.getChangeRequestImpacts(changeRequestId);

        final List<ChangeRequestImpactResponse> response = impacts.stream()
                .map(this::convertToImpactResponse)
                .collect(Collectors.toList());

        log.info("获取变更请求影响分析成功, changeRequestId={}, impactCount={}", changeRequestId, response.size());
        return Result.success(response);
    }

    /**
     * 执行影响分析
     *
     * @param changeRequestId 变更请求ID
     * @param forceRefresh 是否强制重新分析
     * @return 影响分析结果列表
     */
    @PostMapping("/change-requests/{changeRequestId}/impact-analysis")
    @PreAuthorize("hasAuthority('change:update')")
    @Operation(summary = "执行影响分析", description = "对变更请求执行智能影响分析")
    public Result<List<ChangeRequestImpactResponse>> analyzeChangeRequestImpact(
            @PathVariable final Long changeRequestId,
            @RequestParam(defaultValue = "false") final boolean forceRefresh) {

        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("执行变更请求影响分析请求, changeRequestId={}, userId={}, forceRefresh={}", changeRequestId, userId, forceRefresh);

        // 检查权限
        if (!changeRequestService.hasChangeRequestPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限执行此变更请求的影响分析");
        }

        final List<ChangeRequestImpact> impacts = changeRequestService.analyzeChangeRequestImpact(changeRequestId, forceRefresh);

        final List<ChangeRequestImpactResponse> response = impacts.stream()
                .map(this::convertToImpactResponse)
                .collect(Collectors.toList());

        log.info("执行变更请求影响分析成功, changeRequestId={}, impactCount={}", changeRequestId, response.size());
        return Result.success(response);
    }

    /**
     * 获取变更请求审批历史
     *
     * @param changeRequestId 变更请求ID
     * @return 审批历史列表
     */
    @GetMapping("/change-requests/{changeRequestId}/approvals")
    @PreAuthorize("hasAuthority('change:view')")
    @Operation(summary = "获取审批历史", description = "获取变更请求的审批历史记录")
    public Result<List<ChangeRequestApprovalResponse>> getChangeRequestApprovalHistory(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取变更请求审批历史请求, changeRequestId={}, userId={}", changeRequestId, userId);

        // 检查权限
        if (!changeRequestService.hasChangeRequestViewPermission(changeRequestId, userId)) {
            throw new BusinessException(com.promanage.common.domain.ResultCode.FORBIDDEN, "没有权限查看此变更请求的审批历史");
        }

        final List<ChangeRequestApproval> approvals = changeRequestService.getChangeRequestApprovalHistory(changeRequestId);

        final List<ChangeRequestApprovalResponse> response = approvals.stream()
                .map(this::convertToApprovalResponse)
                .collect(Collectors.toList());

        log.info("获取变更请求审批历史成功, changeRequestId={}, approvalCount={}", changeRequestId, response.size());
        return Result.success(response);
    }

    /**
     * 获取变更请求完整时间线
     *
     * @param changeRequestId 变更请求ID
     * @return 时间线响应
     */
    @GetMapping("/change-requests/{changeRequestId}/timeline")
    @PreAuthorize("hasAuthority('change:view')")
    @Operation(summary = "获取完整时间线", description = "获取变更请求全生命周期事件时间线")
    public Result<ChangeRequestTimelineResponse> getChangeRequestTimeline(@PathVariable final Long changeRequestId) {
        final Long userId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "请先登录"));

        log.info("获取变更请求时间线请求, changeRequestId={}, userId={}", changeRequestId, userId);

        final ChangeRequestTimelineResponse response = changeRequestService.getTimeline(changeRequestId, userId);

        log.info("获取变更请求时间线成功, changeRequestId={}, eventCount={}", changeRequestId,
                response.getEvents() != null ? response.getEvents().size() : 0);
        return Result.success(response);
    }

    // 辅助方法

    private ChangeRequestResponse convertToChangeRequestResponse(final ChangeRequest changeRequest) {
        final User requester = changeRequest.getRequesterId() != null ? userService.getById(changeRequest.getRequesterId()) : null;
        final User assignee = changeRequest.getAssigneeId() != null ? userService.getById(changeRequest.getAssigneeId()) : null;
        final User reviewer = changeRequest.getReviewerId() != null ? userService.getById(changeRequest.getReviewerId()) : null;

        return ChangeRequestResponse.builder()
                .id(changeRequest.getId())
                .title(changeRequest.getTitle())
                .description(changeRequest.getDescription())
                .reason(changeRequest.getReason())
                .status(changeRequest.getStatus())
                .priority(Priority.getByCode(changeRequest.getPriority()))
                .impactLevel(changeRequest.getImpactLevel())
                .requesterId(changeRequest.getRequesterId())
                .requesterName(requester != null ? requester.getRealName() : null)
                .requesterAvatar(requester != null ? requester.getAvatar() : null)
                .assigneeId(changeRequest.getAssigneeId())
                .assigneeName(assignee != null ? assignee.getRealName() : null)
                .assigneeAvatar(assignee != null ? assignee.getAvatar() : null)
                .reviewerId(changeRequest.getReviewerId())
                .reviewerName(reviewer != null ? reviewer.getRealName() : null)
                .reviewerAvatar(reviewer != null ? reviewer.getAvatar() : null)
                .projectId(changeRequest.getProjectId())
                .estimatedEffort(changeRequest.getEstimatedEffort())
                .actualEffort(changeRequest.getActualEffort())
                .implementationDate(changeRequest.getImplementationDate())
                .tags(changeRequest.getTags())
                .rollbackPlan(changeRequest.getRollbackPlan())
                .testStrategy(changeRequest.getTestStrategy())
                .impactAnalysis(changeRequest.getImpactAnalysis())
                .changeType(changeRequest.getChangeType())
                .submittedAt(changeRequest.getSubmittedAt())
                .approvedAt(changeRequest.getApprovedAt())
                .implementedAt(changeRequest.getImplementedAt())
                .createTime(changeRequest.getCreateTime())
                .updateTime(changeRequest.getUpdateTime())
                .commentCount(changeRequestService.getChangeRequestCommentCount(changeRequest.getId()))
                .impactCount(changeRequestService.getChangeRequestImpactCount(changeRequest.getId()))
                .build();
    }

    private ChangeRequestImpactResponse convertToImpactResponse(final ChangeRequestImpact impact) {
        String verifiedByName = null;
        if (impact.getVerifiedBy() != null) {
            final User verifier = userService.getById(impact.getVerifiedBy());
            if (verifier != null) {
                verifiedByName = verifier.getRealName();
            }
        }

        final String analysisExplanation = buildAnalysisExplanation(impact);

        return ChangeRequestImpactResponse.builder()
                .id(impact.getId())
                .entityType(impact.getEntityType())
                .entityId(impact.getEntityId())
                .entityTitle(impact.getEntityTitle())
                .impactLevel(impact.getImpactLevel())
                .impactDescription(impact.getImpactDescription())
                .confidenceScore(impact.getConfidenceScore())
                .isVerified(impact.getIsVerified())
                .verifiedBy(verifiedByName)
                .verifiedAt(impact.getVerifiedAt())
                .analysisVersion(impact.getAnalysisVersion())
                .analysisDetails(impact.getAnalysisDetails())
                .analysisExplanation(analysisExplanation)
                .isValid(impact.getIsValid())
                .build();
    }

    /**
     * Generate a human-readable explanation of the impact analysis result.
     */
    private String buildAnalysisExplanation(final ChangeRequestImpact impact) {
        final StringBuilder explanation = new StringBuilder(256);
        explanation.append("影响分析(")
                .append(impact.getAnalysisVersion() != null ? impact.getAnalysisVersion() : "unknown")
                .append("): ")
                .append(switch (impact.getEntityType()) {
                    case "TASK" -> "该变更可能影响任务「" + impact.getEntityTitle() + "」的执行。";
                    case "DOCUMENT" -> "该变更可能需要更新文档「" + impact.getEntityTitle() + "」。";
                    case "TEST_CASE" -> "该变更可能影响测试用例「" + impact.getEntityTitle() + "」的验证结果。";
                    default -> "该变更可能影响实体「" + impact.getEntityTitle() + "」。";
                });

        if (impact.getConfidenceScore() != null) {
            if (impact.getConfidenceScore() >= 0.8) {
                explanation.append(" 置信度较高，建议优先处理。");
            } else if (impact.getConfidenceScore() >= 0.5) {
                explanation.append(" 置信度中等，建议评估后处理。");
            } else {
                explanation.append(" 置信度较低，可酌情处理。");
            }
        }

        if (Boolean.TRUE.equals(impact.getIsVerified())) {
            explanation.append(" 已通过人工验证。");
        }

        return explanation.toString();
    }

    private ChangeRequestApprovalResponse convertToApprovalResponse(final ChangeRequestApproval approval) {
        final User approver = approval.getApproverId() != null ? userService.getById(approval.getApproverId()) : null;

        return ChangeRequestApprovalResponse.builder()
                .id(approval.getId())
                .changeRequestId(approval.getChangeRequestId())
                .approverId(approval.getApproverId())
                .approverName(approver != null ? approver.getRealName() : approval.getApproverName())
                .approverAvatar(approver != null ? approver.getAvatar() : null)
                .approvalStep(approval.getApprovalStep())
                .approvalLevel(approval.getApprovalLevel())
                .status(approval.getStatus())
                .comments(approval.getComments())
                .approvedAt(approval.getApprovedAt())
                .createTime(approval.getCreateTime())
                .updateTime(approval.getUpdateTime())
                .build();
    }

    private Map<String, Object> toCompatibleStats(final IChangeRequestService.ChangeRequestStatistics source) {
        final Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("total", source.getTotalCount());
        stats.put("draft", source.getDraftCount());
        stats.put("underReview", source.getUnderReviewCount());
        stats.put("approved", source.getApprovedCount());
        stats.put("rejected", source.getRejectedCount());
        return stats;
    }
}
