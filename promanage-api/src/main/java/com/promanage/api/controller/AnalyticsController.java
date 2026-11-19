package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.entity.User;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IAnalyticsService;
import com.promanage.service.IUserService;
import com.promanage.service.impl.ActiveMetricsScheduler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "数据分析", description = "统计分析接口")
public class AnalyticsController {

    private final IAnalyticsService analyticsService;
    private final ActiveMetricsScheduler activeMetricsScheduler;
    private final IUserService userService;

    @GetMapping("/analytics/active-metrics")
    @PreAuthorize("hasAuthority('project:view')")
    @Operation(summary = "获取北极星活跃度指标 (WAU/WAT)")
    public Result<Map<String, Integer>> getActiveMetrics() {
        return Result.success(activeMetricsScheduler.getMetricsForOrg(currentOrgId()));
    }

    @GetMapping("/analytics/dashboard")
    @PreAuthorize("hasAuthority('project:view')")
    @Operation(summary = "仪表盘统计")
    public Result<Map<String, Object>> dashboard(@RequestParam(required = false) final Long projectId) {
        return Result.success(analyticsService.getDashboardStats(projectId, currentOrgId()));
    }

    @GetMapping("/analytics/documents")
    @PreAuthorize("hasAuthority('project:view')")
    @Operation(summary = "文档统计")
    public Result<Map<String, Object>> documents(@RequestParam(required = false) final Long projectId) {
        return Result.success(analyticsService.getDocumentStats(projectId, currentOrgId()));
    }

    @GetMapping("/analytics/tasks")
    @PreAuthorize("hasAuthority('project:view')")
    @Operation(summary = "任务统计")
    public Result<Map<String, Object>> tasks(@RequestParam(required = false) final Long projectId) {
        return Result.success(analyticsService.getTaskStats(projectId, currentOrgId()));
    }

    @GetMapping("/analytics/test-cases/reusability")
    @PreAuthorize("hasAuthority('project:view')")
    @Operation(summary = "测试用例复用统计")
    public Result<Map<String, Object>> testCaseReusability(@RequestParam(required = false) final Long projectId) {
        return Result.success(analyticsService.getTestCaseReusability(projectId, currentOrgId()));
    }

    /**
     * 解析当前登录用户所属组织 ID，用于多租户数据隔离。
     * 用户未关联组织时回退到默认组织 1L。
     */
    private Long currentOrgId() {
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED));
        final User user = userService.getById(currentUserId);
        return (user != null && user.getOrganizationId() != null) ? user.getOrganizationId() : 1L;
    }
}
