package com.promanage.api.controller;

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
import com.promanage.service.mapper.UserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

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
    private final UserMapper userMapper;

    @Operation(summary = "发送通知")
    @PreAuthorize("hasAuthority('notification:send')")
    @PostMapping("/send")
    public Result<Boolean> sendNotification(@RequestBody NotificationSendRequest request) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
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
        } catch (Exception e) {
            log.error("发送通知失败", e);
            return Result.error("发送通知失败");
        }
    }

    @Operation(summary = "获取用户通知列表")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("")
    public Result<Page<NotificationResponse>> getUserNotifications(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int size) {
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        Page<Notification> notifications = notificationService.getUserNotifications(currentUserId, page, size);
        
        // 转换为DTO分页
        Page<NotificationResponse> result = new Page<>(notifications.getCurrent(), notifications.getSize(), notifications.getTotal());
        result.setRecords(notificationDtoMapper.toDtoList(notifications.getRecords()));
        
        return Result.success(result);
    }

    @Operation(summary = "获取未读通知数量")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/unread-count")
    public Result<Integer> getUnreadCount() {
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        int count = notificationService.getUnreadCount(currentUserId);
        return Result.success(count);
    }

    @Operation(summary = "获取通知详情")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/{id}")
    public Result<NotificationResponse> getNotificationDetail(@Parameter(description = "通知ID") @PathVariable Long id) {
        Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        Notification notification = notificationService.getNotificationById(id, currentUserId);
        return Result.success(notificationDtoMapper.toDto(notification));
    }

    @Operation(summary = "根据类型获取通知")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/type/{type}")
    public Result<Page<Notification>> getNotificationsByType(
            @Parameter(description = "通知类型") @PathVariable String type,
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") int size) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            Page<Notification> notifications = notificationService.getNotificationsByType(currentUserId, type, page, size);
            return Result.success(notifications);
        } catch (Exception e) {
            log.error("根据类型获取通知失败", e);
            return Result.error("获取通知失败: " + e.getMessage());
        }
    }

    @Operation(summary = "标记通知为已读")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/{id}/read")
    public Result<Boolean> markAsRead(@Parameter(description = "通知ID") @PathVariable Long id) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            boolean result = notificationService.markAsRead(id, currentUserId);
            return result ? Result.success(true) : Result.error("标记已读失败");
        } catch (Exception e) {
            log.error("标记通知已读失败", e);
            return Result.error("标记已读失败: " + e.getMessage());
        }
    }

    @Operation(summary = "批量操作通知")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/batch")
    public Result<Boolean> batchOperation(@RequestBody NotificationActionRequest request) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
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
        } catch (Exception e) {
            log.error("批量操作通知失败", e);
            return Result.error("操作失败: " + e.getMessage());
        }
    }

    @Operation(summary = "标记所有通知为已读")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/mark-all-read")
    public Result<Boolean> markAllAsRead() {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            boolean result = notificationService.markAllAsRead(currentUserId);
            return Result.success(result);
        } catch (Exception e) {
            log.error("标记所有通知已读失败", e);
            return Result.error("标记所有通知已读失败: " + e.getMessage());
        }
    }

    @Operation(summary = "删除通知")
    @PreAuthorize("hasAuthority('notification:delete')")
    @DeleteMapping("/{id}")
    public Result<Boolean> deleteNotification(@Parameter(description = "通知ID") @PathVariable Long id) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            boolean result = notificationService.deleteNotification(id, currentUserId);
            return result ? Result.success(true) : Result.error("删除通知失败");
        } catch (Exception e) {
            log.error("删除通知失败", e);
            return Result.error("删除通知失败: " + e.getMessage());
        }
    }

    @Operation(summary = "批量删除通知（兼容前端协议）")
    @PreAuthorize("hasAuthority('notification:update')")
    @PostMapping("/batch-delete")
    public Result<Map<String, Object>> batchDeleteNotifications(@RequestBody(required = false) Map<String, Object> payload) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            List<Long> ids = extractIds(payload, "ids");
            boolean result = notificationService.deleteNotificationBatch(ids, currentUserId);
            return Result.success(Map.of("success", result, "affectedCount", ids.size()));
        } catch (Exception e) {
            log.error("批量删除通知失败", e);
            return Result.error("批量删除通知失败: " + e.getMessage());
        }
    }

    @Operation(summary = "清空已读通知（兼容前端协议）")
    @PreAuthorize("hasAuthority('notification:update')")
    @DeleteMapping("/clear-read")
    public Result<Map<String, Object>> clearReadNotifications() {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            int affected = notificationService.clearReadNotifications(currentUserId);
            return Result.success(Map.of("success", true, "affectedCount", affected));
        } catch (Exception e) {
            log.error("清空已读通知失败", e);
            return Result.error("清空已读通知失败: " + e.getMessage());
        }
    }

    @Operation(summary = "获取通知设置")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/settings")
    public Result<Map<String, Object>> getNotificationSettings() {
        Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
        User user = userMapper.selectById(currentUserId);
        Map<String, Object> settings = defaultNotificationSettings();
        if (user == null || user.getPreferences() == null || user.getPreferences().isBlank()) {
            return Result.success(settings);
        }
        Map<String, Object> preferences = parsePreferences(user.getPreferences());
        Object value = preferences.get("notificationSettings");
        if (value instanceof Map<?, ?> map) {
            settings.putAll(castMap(map));
        }
        return Result.success(settings);
    }

    @Operation(summary = "更新通知设置")
    @PreAuthorize("hasAuthority('notification:update')")
    @PutMapping("/settings")
    public Result<Map<String, Object>> updateNotificationSettings(@RequestBody(required = false) Map<String, Object> payload) {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            User user = userMapper.selectById(currentUserId);
            if (user == null) {
                return Result.error("用户不存在");
            }
            Map<String, Object> preferences = parsePreferences(user.getPreferences());
            Map<String, Object> mergedSettings = defaultNotificationSettings();
            Object existingSettings = preferences.get("notificationSettings");
            if (existingSettings instanceof Map<?, ?> map) {
                mergedSettings.putAll(castMap(map));
            }
            if (payload != null) {
                mergedSettings.putAll(payload);
            }
            preferences.put("notificationSettings", mergedSettings);
            user.setPreferences(OBJECT_MAPPER.writeValueAsString(preferences));
            userMapper.updateById(user);
            return Result.success(mergedSettings);
        } catch (Exception e) {
            log.error("更新通知设置失败", e);
            return Result.error("更新通知设置失败: " + e.getMessage());
        }
    }

    @Operation(summary = "根据相关数据获取通知")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/related")
    public Result<List<NotificationResponse>> getNotificationsByRelatedData(
            @Parameter(description = "相关数据ID") @RequestParam Long relatedId,
            @Parameter(description = "相关数据类型") @RequestParam String relatedType) {
        try {
            List<Notification> notifications = notificationService.getNotificationsByRelatedData(relatedId, relatedType);
            return Result.success(notificationDtoMapper.toDtoList(notifications));
        } catch (Exception e) {
            log.error("根据相关数据获取通知失败", e);
            return Result.error("获取通知失败: " + e.getMessage());
        }
    }

    @Operation(summary = "手动触发摘要通知分发")
    @PreAuthorize("hasAuthority('notification:send')")
    @PostMapping("/digest/dispatch")
    public Result<Integer> dispatchDigestNow() {
        try {
            int processedGroups = notificationService.dispatchDigestNotificationsNow();
            return Result.success(processedGroups);
        } catch (Exception e) {
            log.error("手动触发摘要分发失败", e);
            return Result.error("手动触发摘要分发失败: " + e.getMessage());
        }
    }

    @Operation(summary = "获取当前用户待摘要通知数量")
    @PreAuthorize("hasAuthority('notification:view')")
    @GetMapping("/digest/pending-count")
    public Result<Long> getPendingDigestCount() {
        try {
            Long currentUserId = SecurityUtils.getCurrentUserId().orElse(null);
            long pendingCount = notificationService.getPendingDigestCount(currentUserId);
            return Result.success(pendingCount);
        } catch (Exception e) {
            log.error("获取待摘要通知数量失败", e);
            return Result.error("获取待摘要通知数量失败: " + e.getMessage());
        }
    }

    private List<Long> extractIds(Map<String, Object> payload, String key) {
        if (payload == null) {
            return List.of();
        }
        Object value = payload.get(key);
        if (!(value instanceof List<?> list)) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (Object item : list) {
            if (item == null) {
                continue;
            }
            if (item instanceof Number n) {
                ids.add(n.longValue());
                continue;
            }
            try {
                ids.add(Long.parseLong(String.valueOf(item)));
            } catch (NumberFormatException ignored) {
                // skip invalid id
            }
        }
        return ids.stream().filter(Objects::nonNull).distinct().toList();
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parsePreferences(String preferencesJson) {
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
        Map<String, Object> types = new LinkedHashMap<>();
        types.put("SYSTEM", true);
        types.put("TASK", true);
        types.put("DOCUMENT", true);
        types.put("CHANGE", true);
        types.put("TEST", true);
        types.put("COMMENT", true);
        types.put("MENTION", true);
        types.put("APPROVAL", true);

        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("emailEnabled", true);
        settings.put("pushEnabled", true);
        settings.put("types", types);
        return settings;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castMap(Map<?, ?> source) {
        Map<String, Object> target = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : source.entrySet()) {
            target.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return target;
    }
}
