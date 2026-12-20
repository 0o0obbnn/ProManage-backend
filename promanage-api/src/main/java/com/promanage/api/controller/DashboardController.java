package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IDashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "多角色工作台", description = "多角色工作台聚合查询")
public class DashboardController {

    private final IDashboardService dashboardService;

    @GetMapping("/dev/task-flow")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "开发工作台任务流")
    public Result<Map<String, Object>> getDevTaskFlow() {
        return Result.success(dashboardService.getDevTaskFlow(currentUserId()));
    }

    @GetMapping("/pm/feedback-aggregate")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "产品反馈聚合")
    public Result<Map<String, Object>> getPmFeedbackAggregate() {
        return Result.success(dashboardService.getPmFeedbackAggregate(currentUserId()));
    }

    @GetMapping("/exec/portfolio")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "高层工作台组合")
    public Result<Map<String, Object>> getExecPortfolio() {
        return Result.success(dashboardService.getExecPortfolio(currentUserId()));
    }

    @GetMapping("/qa/lab")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "QA 实验室")
    public Result<Map<String, Object>> getQaLab() {
        return Result.success(dashboardService.getQaLab(currentUserId()));
    }

    @GetMapping("/ext-auditor/timeline")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "外部审计时间线")
    public Result<Map<String, Object>> getAuditorTimeline() {
        return Result.success(dashboardService.getAuditorTimeline(currentUserId()));
    }

    @GetMapping("/ext-vendor/scope")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "供应商协同范围（待实现）")
    public ResponseEntity<Result<Map<String, Object>>> getVendorScope() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
                .body(Result.error(HttpStatus.NOT_IMPLEMENTED.value(), "外部供应商工作台暂未开放"));
    }

    @GetMapping("/ext-customer/health")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "客户健康度（待实现）")
    public ResponseEntity<Result<Map<String, Object>>> getCustomerHealth() {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
                .body(Result.error(HttpStatus.NOT_IMPLEMENTED.value(), "客户健康度工作台暂未开放"));
    }

    private Long currentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }
}
