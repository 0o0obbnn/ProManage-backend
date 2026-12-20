package com.promanage.service.impl;

import com.promanage.service.INotificationSendService;
import com.promanage.service.INotificationService;
import com.promanage.service.strategy.NotificationStrategy;
import com.promanage.service.strategy.NotificationStrategyFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 通知发送服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationSendServiceImpl implements INotificationSendService {

    private final INotificationService notificationService;
    private final NotificationStrategyFactory strategyFactory;

    @Override
    public boolean sendStrategyNotification(final Long relatedId, final String relatedType, final Long operatorId) {
        try {
            final NotificationStrategy strategy = strategyFactory.getStrategy(relatedType);
            if (strategy == null) {
                log.warn("未找到对应的通知策略, 相关类型: {}", relatedType);
                return false;
            }

            // 获取接收者列表
            final List<Long> recipients = strategy.getRecipients(relatedId, relatedType, operatorId);
            if (recipients.isEmpty()) {
                log.info("没有找到通知接收者, 相关ID: {}, 相关类型: {}", relatedId, relatedType);
                return true;
            }

            // 生成标题和内容
            final String title = strategy.generateTitle(relatedId, relatedType, operatorId);
            final String content = strategy.generateContent(relatedId, relatedType, operatorId);

            // 批量发送通知
            final boolean result = notificationService.sendNotificationBatch(
                recipients, relatedType, title, content, relatedId, relatedType, operatorId
            );

            if (result) {
                log.info("策略通知发送成功, 相关ID: {}, 相关类型: {}, 接收者数量: {}", 
                    relatedId, relatedType, recipients.size());
            }

            return result;
        } catch (Exception e) {
            log.error("发送策略通知失败, 相关ID: {}, 相关类型: {}", relatedId, relatedType, e);
            return false;
        }
    }

    @Override
    public boolean sendCustomNotification(final List<Long> userIds, final String type, final String title, final String content, 
                                        final Long relatedId, final String relatedType, final Long operatorId) {
        try {
            return notificationService.sendNotificationBatch(
                userIds, type, title, content, relatedId, relatedType, operatorId
            );
        } catch (Exception e) {
            log.error("发送自定义通知失败, 类型: {}, 标题: {}", type, title, e);
            return false;
        }
    }
}
