package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.IBillingService;
import com.promanage.service.dto.request.SubscribeRequest;
import com.promanage.service.dto.response.BillingPlanResponse;
import com.promanage.service.dto.response.OrganizationSubscriptionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 计费订阅控制器（M4 计费最小可用：套餐目录 + 订阅状态 + 开通/变更，无支付网关）。
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/billing")
@RequiredArgsConstructor
@Tag(name = "计费订阅", description = "套餐目录与组织订阅管理（开通即生效）")
public class BillingController {

    private final IBillingService billingService;

    @GetMapping("/plans")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "获取套餐目录", description = "返回全部可购套餐及配额说明")
    public Result<List<BillingPlanResponse>> listPlans() {
        return Result.success(billingService.listPlans());
    }

    @GetMapping("/organizations/{orgId}/subscription")
    @PreAuthorize("hasAuthority('org:view')")
    @Operation(summary = "获取组织订阅状态", description = "当前计划、License 与配额用量")
    public Result<OrganizationSubscriptionResponse> getSubscription(@PathVariable final Long orgId) {
        return Result.success(billingService.getSubscription(orgId, requireCurrentUserId()));
    }

    @PostMapping("/organizations/{orgId}/subscription")
    @PreAuthorize("hasAuthority('org:update')")
    @Operation(summary = "开通/变更组织订阅", description = "组织管理员操作：同步 License（配额生效）与组织订阅计划，开通即生效")
    public Result<OrganizationSubscriptionResponse> subscribe(
            @PathVariable final Long orgId,
            @Valid @RequestBody final SubscribeRequest request) {
        final Long operatorId = requireCurrentUserId();
        log.info("开通/变更组织订阅, orgId={}, plan={}, operatorId={}", orgId, request.getPlan(), operatorId);
        return Result.success(billingService.subscribe(orgId, request, operatorId));
    }

    private Long requireCurrentUserId() {
        return SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
    }
}
