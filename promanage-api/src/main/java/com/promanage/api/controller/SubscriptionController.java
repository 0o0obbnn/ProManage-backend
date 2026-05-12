package com.promanage.api.controller;

import com.promanage.api.dto.request.CreateSubscriptionRequest;
import com.promanage.api.dto.request.UpdateSubscriptionRequest;
import com.promanage.common.domain.Result;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.Subscription;
import com.promanage.service.service.ISubscriptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "订阅管理", description = "订阅管理接口")
public class SubscriptionController {

    private final ISubscriptionService subscriptionService;

    @GetMapping("/subscriptions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "获取订阅列表")
    public Result<List<Subscription>> list() {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        return Result.success(subscriptionService.listSubscriptions(userId));
    }

    @PostMapping("/subscriptions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "创建订阅")
    public Result<Subscription> create(@Valid @RequestBody CreateSubscriptionRequest request) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        Subscription subscription = new Subscription();
        subscription.setUserId(userId);
        subscription.setPlan(request.getPlan());
        subscription.setStatus(request.getStatus());
        subscription.setAutoRenew(request.getAutoRenew());
        subscription.setStartAt(request.getStartAt());
        subscription.setEndAt(request.getEndAt());
        return Result.success(subscriptionService.createSubscription(subscription));
    }

    @PutMapping("/subscriptions/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "更新订阅")
    public Result<Subscription> update(@PathVariable Long id, @RequestBody UpdateSubscriptionRequest request) {
        Subscription subscription = new Subscription();
        subscription.setPlan(request.getPlan());
        subscription.setStatus(request.getStatus());
        subscription.setAutoRenew(request.getAutoRenew());
        subscription.setStartAt(request.getStartAt());
        subscription.setEndAt(request.getEndAt());
        return Result.success(subscriptionService.updateSubscription(id, subscription));
    }

    @DeleteMapping("/subscriptions/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "删除订阅")
    public Result<Void> delete(@PathVariable Long id) {
        Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        subscriptionService.deleteSubscription(id, userId);
        return Result.success();
    }
}
