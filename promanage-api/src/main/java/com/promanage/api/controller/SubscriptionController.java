package com.promanage.api.controller;

import com.promanage.api.dto.request.CreateSubscriptionRequest;
import com.promanage.api.dto.request.UpdateSubscriptionRequest;
import com.promanage.common.domain.Result;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.entity.ContentFollow;
import com.promanage.service.entity.Subscription;
import com.promanage.service.ISubscriptionService;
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

    // ========== Plan Subscription Endpoints ==========

    @GetMapping("/subscriptions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "获取订阅列表")
    public Result<List<Subscription>> list() {
        final Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        return Result.success(subscriptionService.listSubscriptions(userId));
    }

    @PostMapping("/subscriptions")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "创建订阅")
    public Result<Subscription> create(@Valid @RequestBody final CreateSubscriptionRequest request) {
        final Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        final Subscription subscription = new Subscription();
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
    public Result<Subscription> update(@PathVariable final Long id, @RequestBody final UpdateSubscriptionRequest request) {
        final Subscription subscription = new Subscription();
        subscription.setPlan(request.getPlan());
        subscription.setStatus(request.getStatus());
        subscription.setAutoRenew(request.getAutoRenew());
        subscription.setStartAt(request.getStartAt());
        subscription.setEndAt(request.getEndAt());
        final Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        return Result.success(subscriptionService.updateSubscription(id, subscription, userId));
    }

    @DeleteMapping("/subscriptions/{id}")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "删除订阅")
    public Result<Void> delete(@PathVariable final Long id) {
        final Long userId = SecurityUtils.getCurrentUserId().orElse(null);
        subscriptionService.deleteSubscription(id, userId);
        return Result.success();
    }

    // ========== Content Follow Endpoints ==========

    @PostMapping("/follows")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "关注项目或文档", description = "显式关注一个项目或文档，用于订阅动态流")
    public Result<ContentFollow> follow(
            @RequestParam final String targetType,
            @RequestParam final Long targetId) {
        final Long userId = SecurityUtils.getCurrentUserId().orElseThrow();
        return Result.success(subscriptionService.follow(userId, targetType, targetId));
    }

    @DeleteMapping("/follows")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "取消关注项目或文档")
    public Result<Void> unfollow(
            @RequestParam final String targetType,
            @RequestParam final Long targetId) {
        final Long userId = SecurityUtils.getCurrentUserId().orElseThrow();
        subscriptionService.unfollow(userId, targetType, targetId);
        return Result.success();
    }

    @GetMapping("/follows")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "查询我的关注列表", description = "返回当前用户的所有关注记录，可选按目标类型过滤")
    public Result<List<ContentFollow>> listFollows(
            @RequestParam(required = false) final String targetType) {
        final Long userId = SecurityUtils.getCurrentUserId().orElseThrow();
        if (targetType != null) {
            // Return only target IDs for the given type
            final List<Long> targetIds = subscriptionService.listFollowedTargetIds(userId, targetType);
            // Build lightweight ContentFollow objects for the response
            final List<ContentFollow> follows = targetIds.stream()
                    .map(id -> {
                        final ContentFollow cf = new ContentFollow();
                        cf.setUserId(userId);
                        cf.setTargetType(targetType);
                        cf.setTargetId(id);
                        return cf;
                    })
                    .toList();
            return Result.success(follows);
        }
        return Result.success(subscriptionService.listFollows(userId));
    }

    @GetMapping("/follows/check")
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "检查是否已关注指定目标")
    public Result<Boolean> checkFollowing(
            @RequestParam final String targetType,
            @RequestParam final Long targetId) {
        final Long userId = SecurityUtils.getCurrentUserId().orElseThrow();
        return Result.success(subscriptionService.isFollowing(userId, targetType, targetId));
    }
}
