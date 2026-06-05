package com.promanage.api.controller;

import com.promanage.common.domain.Result;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.INotificationRuleService;
import com.promanage.service.dto.request.NotificationRuleRequest;
import com.promanage.service.entity.NotificationRule;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Notification rule configuration controller.
 * Allows users to manage which notifications they receive and through which channels.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/notifications/rules")
@RequiredArgsConstructor
@Tag(name = "Notification Rule Management", description = "Notification rule configuration APIs")
public class NotificationRuleController {

    private final INotificationRuleService notificationRuleService;

    @Operation(summary = "List current user's notification rules")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping
    public Result<List<NotificationRule>> getUserRules() {
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        List<NotificationRule> rules = notificationRuleService.getUserRules(currentUserId);
        return Result.success(rules);
    }

    @Operation(summary = "Create a notification rule")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping
    public Result<NotificationRule> createRule(@RequestBody NotificationRuleRequest request) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            NotificationRule rule = notificationRuleService.createRule(
                    currentUserId,
                    request.getEventType(),
                    request.getChannel(),
                    request.getDigestMode(),
                    request.getDigestWindowMinutes());
            return Result.success(rule);
        } catch (Exception e) {
            log.error("Failed to create notification rule", e);
            return Result.error("Failed to create notification rule: " + e.getMessage());
        }
    }

    @Operation(summary = "Update a notification rule")
    @PreAuthorize("hasAuthority('notification:update')")
    @PutMapping("/{id}")
    public Result<NotificationRule> updateRule(
            @Parameter(description = "Rule ID") @PathVariable Long id,
            @RequestBody NotificationRuleRequest request) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            NotificationRule rule = notificationRuleService.updateRule(
                    id,
                    currentUserId,
                    request.getEnabled(),
                    request.getChannel(),
                    request.getDigestMode(),
                    request.getDigestWindowMinutes());
            return Result.success(rule);
        } catch (Exception e) {
            log.error("Failed to update notification rule", e);
            return Result.error("Failed to update notification rule: " + e.getMessage());
        }
    }

    @Operation(summary = "Delete a notification rule")
    @PreAuthorize("hasAuthority('notification:delete')")
    @DeleteMapping("/{id}")
    public Result<Boolean> deleteRule(
            @Parameter(description = "Rule ID") @PathVariable Long id) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            notificationRuleService.deleteRule(id, currentUserId);
            return Result.success(true);
        } catch (Exception e) {
            log.error("Failed to delete notification rule", e);
            return Result.error("Failed to delete notification rule: " + e.getMessage());
        }
    }
}
