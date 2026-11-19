package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.security.SecurityUtils;
import com.promanage.service.dto.response.NotificationDigestDispatchCandidate;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.NotificationRule;
import com.promanage.service.INotificationRuleService;
import com.promanage.service.INotificationService;
import com.promanage.service.mapper.NotificationMapper;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.notification.DeliveryResult;
import com.promanage.service.notification.NotificationDeliveryChannel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 通知服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl extends ServiceImpl<NotificationMapper, Notification> implements INotificationService {

    private static final String DIGEST_MODE_INSTANT = "INSTANT";

    private final NotificationMapper notificationMapper;
    private final IWebSocketMessageService webSocketMessageService;
    private final INotificationRuleService notificationRuleService;
    private final List<NotificationDeliveryChannel> deliveryChannels;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sendNotification(final Long userId, final String type, final String title, final String content) {
        return sendNotification(userId, type, title, content, null, null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sendNotification(final Long userId, final String type, final String title, final String content,
                                  final Long relatedId, final String relatedType, final Long creatorId) {
        try {
            // Check notification rule before sending
            if (!notificationRuleService.isNotificationEnabled(userId, type)) {
                log.debug("Notification suppressed by user rule: userId={}, type={}", userId, type);
                return true; // treat as success - user opted out
            }
            final Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setType(type);
            notification.setTitle(title);
            notification.setContent(content);
            notification.setRelatedId(relatedId);
            notification.setRelatedType(relatedType);
            notification.setIsRead(false);
            notification.setCreatorId(creatorId);
            final boolean instantDelivery = isInstantDelivery(userId, type);
            notification.setDigestDispatched(instantDelivery);

            final int result = notificationMapper.insert(notification);
            if (result > 0) {
                log.info("通知发送成功, 用户ID: {}, 类型: {}, 标题: {}", userId, type, title);

                if (instantDelivery) {
                    // Push via WebSocket
                    try {
                        webSocketMessageService.sendNotificationToUser(userId, title, content, relatedId, relatedType);
                    } catch (Exception e) {
                        log.warn("发送WebSocket消息失败, 用户ID: {}, 错误: {}", userId, e.getMessage());
                    }

                    // Dispatch to external delivery channels
                    dispatchToExternalChannels(userId, type, title, content);
                } else {
                    final int digestWindowMinutes = safeDigestWindowMinutes(userId, type);
                    log.info("通知进入摘要队列, 用户ID: {}, 类型: {}, 窗口: {} 分钟", userId, type, digestWindowMinutes);
                }
            }
            return result > 0;
        } catch (Exception e) {
            log.error("通知发送失败, 用户ID: {}, 类型: {}, 错误: {}", userId, type, e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sendNotificationBatch(final List<Long> userIds, final String type, final String title, final String content) {
        return sendNotificationBatch(userIds, type, title, content, null, null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sendNotificationBatch(final List<Long> userIds, final String type, final String title, final String content,
                                       final Long relatedId, final String relatedType, final Long creatorId) {
        try {
            // Filter out users who have disabled this notification type
            final List<Long> enabledUserIds = userIds.stream()
                    .filter(uid -> notificationRuleService.isNotificationEnabled(uid, type))
                    .toList();
            if (enabledUserIds.isEmpty()) {
                log.debug("All users have disabled notification type={}, skipping batch", type);
                return true;
            }

            final List<Notification> notifications = enabledUserIds.stream().map(userId -> {
                final Notification notification = new Notification();
                notification.setUserId(userId);
                notification.setType(type);
                notification.setTitle(title);
                notification.setContent(content);
                notification.setRelatedId(relatedId);
                notification.setRelatedType(relatedType);
                notification.setIsRead(false);
                notification.setCreatorId(creatorId);
                notification.setDigestDispatched(isInstantDelivery(userId, type));
                return notification;
            }).toList();

            final boolean result = saveBatch(notifications);
            if (result) {
                log.info("批量通知发送成功, 用户数量: {}, 类型: {}, 标题: {}", enabledUserIds.size(), type, title);
                final Map<Long, Boolean> deliveryModeMap = notifications.stream()
                        .collect(Collectors.toMap(
                                Notification::getUserId,
                                Notification::getDigestDispatched,
                                (left, right) -> left));
                final List<Long> instantUserIds = enabledUserIds.stream()
                        .filter(uid -> Boolean.TRUE.equals(deliveryModeMap.get(uid)))
                        .toList();
                final List<Long> digestUserIds = enabledUserIds.stream()
                        .filter(uid -> !Boolean.TRUE.equals(deliveryModeMap.get(uid)))
                        .toList();

                // Push via WebSocket
                if (!instantUserIds.isEmpty()) {
                    try {
                        webSocketMessageService.sendNotificationToUsers(instantUserIds, title, content, relatedId, relatedType);
                    } catch (Exception e) {
                        log.warn("批量发送WebSocket消息失败, 用户数量: {}, 错误: {}", instantUserIds.size(), e.getMessage());
                    }
                }

                // Dispatch to external delivery channels for each instant user
                for (final Long userId : instantUserIds) {
                    dispatchToExternalChannels(userId, type, title, content);
                }
                for (final Long userId : digestUserIds) {
                    final int digestWindowMinutes = safeDigestWindowMinutes(userId, type);
                    log.info("通知进入摘要队列, 用户ID: {}, 类型: {}, 窗口: {} 分钟", userId, type, digestWindowMinutes);
                }
            }
            return result;
        } catch (Exception e) {
            log.error("批量通知发送失败, 用户数量: {}, 类型: {}, 错误: {}", userIds.size(), type, e.getMessage(), e);
            return false;
        }
    }

    /**
     * Dispatch notification to all external delivery channels configured for this user/event.
     * Failures are logged but never propagated -- in-app notification is already persisted.
     */
    private void dispatchToExternalChannels(final Long userId, final String type, final String title, final String content) {
        if (deliveryChannels == null || deliveryChannels.isEmpty()) {
            return;
        }

        final List<NotificationRule> enabledRules = notificationRuleService.getEnabledRules(userId, type);
        for (final NotificationDeliveryChannel channel : deliveryChannels) {
            // Only dispatch if the user has an enabled rule for this channel
            final boolean hasEnabledRule = enabledRules.stream()
                    .anyMatch(rule -> channel.getChannelName().equals(rule.getChannel()));
            if (!hasEnabledRule) {
                continue;
            }

            try {
                final DeliveryResult deliveryResult = channel.deliver(userId, title, content);
                if (!deliveryResult.success()) {
                    log.warn("External delivery failed: channel={}, userId={}, error={}",
                            channel.getChannelName(), userId, deliveryResult.message());
                }
            } catch (Exception e) {
                log.warn("External delivery skipped after channel exception: channel={}, userId={}, error={}",
                        channel.getChannelName(), userId, e.getMessage());
                log.debug("External delivery exception stack trace", e);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int dispatchDigestNotificationsNow() {
        return dispatchDigestNotificationsInternal();
    }

    private int dispatchDigestNotificationsInternal() {
        final List<NotificationDigestDispatchCandidate> candidates = notificationMapper.findDispatchableDigestCandidates();
        if (candidates == null || candidates.isEmpty()) {
            return 0;
        }

        int processedGroups = 0;
        for (final NotificationDigestDispatchCandidate candidate : candidates) {
            final Long userId = candidate.getUserId();
            final String eventType = candidate.getEventType();
            final Long pendingCount = candidate.getPendingCount() == null ? 0L : candidate.getPendingCount();
            final String title = "通知摘要";
            final String content = String.format("你有 %d 条 %s 类型新通知（%s）",
                    pendingCount, eventType, candidate.getDigestMode());

            try {
                webSocketMessageService.sendNotificationToUser(userId, title, content, null, "DIGEST");
            } catch (Exception e) {
                log.warn("发送摘要WebSocket消息失败, 用户ID: {}, 类型: {}, 错误: {}",
                        userId, eventType, e.getMessage());
            }

            dispatchToExternalChannels(userId, eventType, title, content);

            final int affected = notificationMapper.markDigestDispatched(
                    userId, eventType, candidate.getLastCreateTime());
            log.info("摘要通知分发完成, 用户ID: {}, 类型: {}, 分发条数: {}",
                    userId, eventType, affected);
            processedGroups++;
        }
        return processedGroups;
    }

    @Override
    @Transactional(readOnly = true)
    public long getPendingDigestCount(final Long userId) {
        return notificationMapper.countPendingDigestByUserId(userId);
    }

    private boolean isInstantDelivery(final Long userId, final String type) {
        try {
            final String digestMode = notificationRuleService.getDigestMode(userId, type);
            return digestMode == null || DIGEST_MODE_INSTANT.equalsIgnoreCase(digestMode.trim());
        } catch (Exception e) {
            log.warn("读取摘要偏好失败，回退为即时通知: userId={}, type={}, error={}", userId, type, e.getMessage());
            return true;
        }
    }

    private int safeDigestWindowMinutes(final Long userId, final String type) {
        try {
            return Math.max(notificationRuleService.getDigestWindowMinutes(userId, type), 0);
        } catch (Exception e) {
            log.warn("读取摘要窗口失败，回退为 0 分钟: userId={}, type={}, error={}", userId, type, e.getMessage());
            return 0;
        }
    }

    @Override
    public Page<Notification> getUserNotifications(final Long userId, final int page, final int size) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能查看自己的通知
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能查看自己的通知");
        }

        final Page<Notification> pageParam = new Page<>(page, size);
        final QueryWrapper<Notification> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId)
                   .eq("deleted", false)
                   .orderByDesc("create_time");
        return notificationMapper.selectPage(pageParam, queryWrapper);
    }

    @Override
    public int getUnreadCount(final Long userId) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能查看自己的未读数量
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能查看自己的通知统计");
        }

        return notificationMapper.countUnreadByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markAsRead(final Long notificationId, final Long userId) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能标记自己的通知
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能标记自己的通知");
        }

        // 验证通知是否属于当前用户
        final Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "通知不存在");
        }
        if (!userId.equals(notification.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "此通知不属于您");
        }

        try {
            final int result = notificationMapper.markAsRead(notificationId, userId);
            if (result > 0) {
                log.info("通知标记已读成功, 通知ID: {}, 用户ID: {}", notificationId, userId);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("通知标记已读失败, 通知ID: {}, 用户ID: {}, 错误: {}", notificationId, userId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markAsReadBatch(final List<Long> notificationIds, final Long userId) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能批量标记自己的通知
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能标记自己的通知");
        }

        try {
            final int result = notificationMapper.markAsReadBatch(notificationIds, userId);
            if (result > 0) {
                log.info("批量通知标记已读成功, 通知数量: {}, 用户ID: {}", result, userId);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("批量通知标记已读失败, 用户ID: {}, 错误: {}", userId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean markAllAsRead(final Long userId) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能标记全部自己的通知
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能标记自己的全部通知");
        }

        try {
            final int result = notificationMapper.markAllAsRead(userId);
            log.info("用户所有通知标记已读成功, 影响行数: {}, 用户ID: {}", result, userId);
            return result >= 0;
        } catch (Exception e) {
            log.error("用户所有通知标记已读失败, 用户ID: {}, 错误: {}", userId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteNotification(final Long notificationId, final Long userId) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能删除自己的通知
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能删除自己的通知");
        }

        // 验证通知是否属于当前用户
        final Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "通知不存在");
        }
        if (!userId.equals(notification.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "此通知不属于您");
        }

        try {
            final int result = notificationMapper.deleteNotification(notificationId, userId);
            if (result > 0) {
                log.info("通知删除成功, 通知ID: {}, 用户ID: {}", notificationId, userId);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("通知删除失败, 通知ID: {}, 用户ID: {}, 错误: {}", notificationId, userId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Notification getNotificationById(final Long notificationId, final Long userId) {
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能查看自己的通知");
        }
        final Notification notification = notificationMapper.selectById(notificationId);
        if (notification == null || Boolean.TRUE.equals(notification.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "通知不存在");
        }
        if (!Objects.equals(notification.getUserId(), userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "此通知不属于您");
        }
        return notification;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteNotificationBatch(final List<Long> notificationIds, final Long userId) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能批量删除自己的通知
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能删除自己的通知");
        }

        try {
            final int result = notificationMapper.deleteNotificationBatch(notificationIds, userId);
            if (result > 0) {
                log.info("批量通知删除成功, 删除数量: {}, 用户ID: {}", result, userId);
                return true;
            }
            return false;
        } catch (Exception e) {
            log.error("批量通知删除失败, 用户ID: {}, 错误: {}", userId, e.getMessage(), e);
            return false;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int clearReadNotifications(final Long userId) {
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能清理自己的通知");
        }
        final List<Long> readIds = notificationMapper.findByUserId(userId).stream()
                .filter(item -> Boolean.TRUE.equals(item.getIsRead()))
                .map(Notification::getId)
                .toList();
        if (readIds.isEmpty()) {
            return 0;
        }
        return notificationMapper.deleteNotificationBatch(readIds, userId);
    }

    @Override
    public Page<Notification> getNotificationsByType(final Long userId, final String type, final int page, final int size) {
        // 获取当前用户
        final Long currentUserId = SecurityUtils.getCurrentUserId()
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录"));

        // 用户只能查看自己的通知
        if (!currentUserId.equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您只能查看自己的通知");
        }

        final Page<Notification> pageParam = new Page<>(page, size);
        final QueryWrapper<Notification> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("user_id", userId)
                   .eq("type", type)
                   .eq("deleted", false)
                   .orderByDesc("create_time");
        return notificationMapper.selectPage(pageParam, queryWrapper);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Notification> getNotificationsByRelatedData(final Long relatedId, final String relatedType, final Long userId) {
        // SP-2 S9: 强制按 userId 过滤,防止跨用户越权读取通知(原实现无 user_id 过滤可拉全系统通知)
        return notificationMapper.findByRelatedData(relatedId, relatedType, userId);
    }
}
