package com.promanage.service;

import java.util.List;

/**
 * 通知发送服务接口
 */
public interface INotificationSendService {

    /**
     * 发送策略通知
     */
    boolean sendStrategyNotification(Long relatedId, String relatedType, Long operatorId);

    /**
     * 发送自定义通知
     */
    boolean sendCustomNotification(List<Long> userIds, String type, String title, String content, 
                                 Long relatedId, String relatedType, Long operatorId);
}
