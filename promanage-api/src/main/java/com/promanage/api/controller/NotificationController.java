package com.promanage.api.controller;

import com.promanage.api.dto.request.BatchIdRequest;
import com.promanage.api.dto.request.NotificationSettingsRequest;
import jakarta.validation.Valid;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.common.domain.Result;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.api.dto.response.NotificationResponse;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.common.entity.User;
import com.promanage.service.dto.request.NotificationActionRequest;
import com.promanage.service.dto.request.NotificationSendRequest;
import com.promanage.service.entity.Notification;
import com.promanage.service.INotificationService;
import com.promanage.api.mapper.NotificationDtoMapper;
import com.promanage.service.IUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 通知控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@Tag(name = "通知管理", description = "通知相关接口")
public class NotificationController {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final INotificationService notificationService;
    private final NotificationDtoMapper notificationDtoMapper;
    private final IUserService userService;  // SP-2 修承重墙§2.2: Controller 禁直调 Mapper,改走 Service

    @Operation(summary = "发送通知")
    @PreAuthorize("hasAuthority('notification:send')")
    @PostMapping("/send")
    public Result<Boolean> sendNotification(@RequestBody final NotificationSendRequest request) {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        boolean result;

        if (request.getUserIds() != null && request.getUserIds().size() > 1) {
            // 批量发送
            result = notificationService.sendNotificationBatch(
                request.getUserIds(),
                request.getType(),
                request.getTitle(),
                request.getContent(),
                request.getRelatedId(),
                request.getRelatedType(),
                currentUserId
            );
        } else if (request.getUserIds() != null && request.getUserIds().size() == 1) {
            // 单个发送
            result = notificationService.sendNotification(
                request.getUserIds().get(0),
                request.getType(),
                request.getTitle(),
                request.getContent(),
                request.getRelatedId(),
                request.getRelatedType(),
                currentUserId
            );
        } else {
            return Result.error("接收者不能为空");
        }

        return result ? Result.success(true) : Result.error("发送通知失败");
    }

    @Operation(summary = "获取用户通知列表")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("")
    public Result<Page<NotificationResponse>> getUserNotifications(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") final int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") final int size) {
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        final Page<Notification> notifications = notificationService.getUserNotifications(currentUserId, page, size);

        // 转换为DTO分页
        final Page<NotificationResponse> result = new Page<>(notifications.getCurrent(), notifications.getSize(), notifications.getTotal());
        result.setRecords(notificationDtoMapper.toDtoList(notifications.getRecords()));

        return Result.success(result);
    }

    @Operation(summary = "获取未读通知数量")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/unread-count")
    public Result<Integer> getUnreadCount() {
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        final int count = notificationService.getUnreadCount(currentUserId);
        return Result.success(count);
    }

    @Operation(summary = "获取通知详情")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/{id}")
    public Result<NotificationResponse> getNotificationDetail(@Parameter(description = "通知ID") @PathVariable final Long id) {
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        final Notification notification = notificationService.getNotificationById(id, currentUserId);
        return Result.success(notificationDtoMapper.toDto(notification));
    }

    @Operation(summary = "根据类型获取通知")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/type/{type}")
    public Result<Page<Notification>> getNotificationsByType(
            @Parameter(description = "通知类型") @PathVariable final String type,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") final int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") final int size) {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final Page<Notification> notifications = notificationService.getNotificationsByType(currentUserId, type, page, size);
        return Result.success(notifications);
    }

    @Operation(summary = "标记通知为已读")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/{id}/read")
    public Result<Boolean> markAsRead(@Parameter(description = "通知ID") @PathVariable final Long id) {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final boolean result = notificationService.markAsRead(id, currentUserId);
        return result ? Result.success(true) : Result.error("标记已读失败");
    }

    @Operation(summary = "批量操作通知")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/batch")
    public Result<Boolean> batchOperation(@RequestBody final NotificationActionRequest request) {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        boolean result;

        if ("read".equals(request.getAction())) {
            // 批量标记已读
            result = notificationService.markAsReadBatch(request.getNotificationIds(), currentUserId);
        } else if ("delete".equals(request.getAction())) {
            // 批量删除
            result = notificationService.deleteNotificationBatch(request.getNotificationIds(), currentUserId);
        } else {
            return Result.error("不支持的操作类型");
        }

        return result ? Result.success(true) : Result.error("操作失败");
    }

    @Operation(summary = "标记所有通知为已读")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/mark-all-read")
    public Result<Boolean> markAllAsRead() {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final boolean result = notificationService.markAllAsRead(currentUserId);
        return Result.success(result);
    }

    @Operation(summary = "删除通知")
    @PreAuthorize("hasAuthority('notification:delete')")
    @DeleteMapping("/{id}")
    public Result<Boolean> deleteNotification(@Parameter(description = "通知ID") @PathVariable final Long id) {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final boolean result = notificationService.deleteNotification(id, currentUserId);
        return result ? Result.success(true) : Result.error("删除通知失败");
    }

    @Operation(summary = "批量删除通知（兼容前端协议）")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/batch-delete")
    public Result<Map<String, Object>> batchDeleteNotifications(@Valid @RequestBody final BatchIdRequest request) {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final List<Long> ids = request.getIds() != null ? request.getIds() : List.of();
        final boolean result = notificationService.deleteNotificationBatch(ids, currentUserId);
        return Result.success(Map.of("success", result, "affectedCount", ids.size()));
    }

    @Operation(summary = "清空已读通知（兼容前端协议）")
    @PreAuthorize("hasAuthority('notification:update')")
    @DeleteMapping("/clear-read")
    public Result<Map<String, Object>> clearReadNotifications() {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final int affected = notificationService.clearReadNotifications(currentUserId);
        return Result.success(Map.of("success", true, "affectedCount", affected));
    }

    @Operation(summary = "获取通知设置")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/settings")
    public Result<Map<String, Object>> getNotificationSettings() {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final User user = userService.getById(currentUserId);
        final Map<String, Object> settings = defaultNotificationSettings();
        if (user == null || user.getPreferences() == null || user.getPreferences().isBlank()) {
            return Result.success(settings);
        }
        final Map<String, Object> preferences = parsePreferences(user.getPreferences());
        final Object value = preferences.get("notificationSettings");
        if (value instanceof Map<?, ?> map) {
            settings.putAll(castMap(map));
        }
        return Result.success(settings);
    }

    @Operation(summary = "更新通知设置")
    @PreAuthorize("hasAuthority('notification:update')")
    @PutMapping("/settings")
    public Result<Map<String, Object>> updateNotificationSettings(@Valid @RequestBody(required = false) final NotificationSettingsRequest payload) throws JsonProcessingException {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final User user = userService.getById(currentUserId);
        if (user == null) {
            return Result.error("用户不存在");
        }
        final Map<String, Object> preferences = parsePreferences(user.getPreferences());
        final Map<String, Object> mergedSettings = defaultNotificationSettings();
        final Object existingSettings = preferences.get("notificationSettings");
        if (existingSettings instanceof Map<?, ?> map) {
            mergedSettings.putAll(castMap(map));
        }
        if (payload != null) {
            if (payload.getEmailEnabled() != null) {
                mergedSettings.put("emailEnabled", payload.getEmailEnabled());
            }
            if (payload.getPushEnabled() != null) {
                mergedSettings.put("pushEnabled", payload.getPushEnabled());
            }
            if (payload.getTypes() != null) {
                mergedSettings.put("types", payload.getTypes());
            }
        }
        preferences.put("notificationSettings", mergedSettings);
        user.setPreferences(OBJECT_MAPPER.writeValueAsString(preferences));
        userService.update(user.getId(), user);
        return Result.success(mergedSettings);
    }

    @Operation(summary = "根据相关数据获取通知")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/related")
    public Result<List<NotificationResponse>> getNotificationsByRelatedData(
            @Parameter(description = "相关数据ID") @RequestParam final Long relatedId,
            @Parameter(description = "相关数据类型") @RequestParam final String relatedType) {
        // SP-2 S9: 取当前用户并透传,Service/Mapper 按 user_id 过滤,防止跨用户越权
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        final List<Notification> notifications = notificationService.getNotificationsByRelatedData(relatedId, relatedType, currentUserId);
        return Result.success(notificationDtoMapper.toDtoList(notifications));
    }

    @Operation(summary = "手动触发摘要通知分发")
    @PreAuthorize("hasAuthority('notification:send')")
    @PostMapping("/digest/dispatch")
    public Result<Integer> dispatchDigestNow() {
        final int processedGroups = notificationService.dispatchDigestNotificationsNow();
        return Result.success(processedGroups);
    }

    @Operation(summary = "获取当前用户待摘要通知数量")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/digest/pending-count")
    public Result<Long> getPendingDigestCount() {
        final Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        final long pendingCount = notificationService.getPendingDigestCount(currentUserId);
        return Result.success(pendingCount);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parsePreferences(final String preferencesJson) {
        if (preferencesJson == null || preferencesJson.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return OBJECT_MAPPER.readValue(preferencesJson, Map.class);
        } catch (Exception ex) {
            log.warn("解析用户 preferences 失败，将覆盖旧值: {}", ex.getMessage());
            return new LinkedHashMap<>();
        }
    }

    private Map<String, Object> defaultNotificationSettings() {
        final Map<String, Object> types = new LinkedHashMap<>();
        types.put("SYSTEM", true);
        types.put("TASK", true);
        types.put("DOCUMENT", true);
        types.put("CHANGE", true);
        types.put("TEST", true);
        types.put("COMMENT", true);
        types.put("MENTION", true);
        types.put("APPROVAL", true);

        final Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("emailEnabled", true);
        settings.put("pushEnabled", true);
        settings.put("types", types);
        return settings;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castMap(final Map<?, ?> source) {
        final Map<String, Object> target = new LinkedHashMap<>();
        for (final Map.Entry<?, ?> entry : source.entrySet()) {
            target.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return target;
    }
}
