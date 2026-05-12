package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.service.service.IAnalyticsService;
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

    @GetMapping("/analytics/dashboard")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "仪表盘统计")
    public Result<Map<String, Object>> dashboard(@RequestParam(required = false) Long projectId) {
        return Result.success(analyticsService.getDashboardStats(projectId));
    }

    @GetMapping("/analytics/documents")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "文档统计")
    public Result<Map<String, Object>> documents(@RequestParam(required = false) Long projectId) {
        return Result.success(analyticsService.getDocumentStats(projectId));
    }

    @GetMapping("/analytics/tasks")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "任务统计")
    public Result<Map<String, Object>> tasks(@RequestParam(required = false) Long projectId) {
        return Result.success(analyticsService.getTaskStats(projectId));
    }

    @GetMapping("/analytics/test-cases/reusability")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "测试用例复用统计")
    public Result<Map<String, Object>> testCaseReusability(@RequestParam(required = false) Long projectId) {
        return Result.success(analyticsService.getTestCaseReusability(projectId));
    }
}
