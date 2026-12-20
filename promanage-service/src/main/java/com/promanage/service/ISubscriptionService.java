package com.promanage.service;

import com.promanage.service.entity.ContentFollow;
import com.promanage.service.entity.Subscription;

import java.util.List;

public interface ISubscriptionService {
    List<Subscription> listSubscriptions(Long userId);
    Subscription createSubscription(Subscription subscription);
    Subscription updateSubscription(Long id, Subscription subscription, Long userId);
    void deleteSubscription(Long id, Long userId);

    // ========== Content Follow Methods ==========

    /**
     * 关注指定目标（项目或文档）。
     *
     * @param userId     关注用户ID
     * @param targetType 目标类型: "PROJECT" / "DOCUMENT"
     * @param targetId   目标ID
     * @return 关注记录
     */
    ContentFollow follow(Long userId, String targetType, Long targetId);

    /**
     * 取消关注指定目标。
     *
     * @param userId     用户ID
     * @param targetType 目标类型: "PROJECT" / "DOCUMENT"
     * @param targetId   目标ID
     */
    void unfollow(Long userId, String targetType, Long targetId);

    /**
     * 查询用户的所有关注记录。
     *
     * @param userId 用户ID
     * @return 关注记录列表
     */
    List<ContentFollow> listFollows(Long userId);

    /**
     * 查询用户关注的指定类型的目标ID列表。
     *
     * @param userId     用户ID
     * @param targetType 目标类型: "PROJECT" / "DOCUMENT"
     * @return 目标ID列表
     */
    List<Long> listFollowedTargetIds(Long userId, String targetType);

    /**
     * 检查用户是否已关注指定目标。
     *
     * @param userId     用户ID
     * @param targetType 目标类型
     * @param targetId   目标ID
     * @return true 表示已关注
     */
    boolean isFollowing(Long userId, String targetType, Long targetId);
}
