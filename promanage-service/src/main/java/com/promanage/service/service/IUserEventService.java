package com.promanage.service.service;

import com.promanage.service.dto.request.UserEventBatchRequest;

/**
 * 用户行为事件服务
 */
public interface IUserEventService {

    /**
     * 批量写入用户行为事件
     *
     * @param request 批量事件请求
     * @param userId  当前用户ID
     * @return 成功写入的事件数
     */
    long ingestBatch(UserEventBatchRequest request, Long userId);
}
