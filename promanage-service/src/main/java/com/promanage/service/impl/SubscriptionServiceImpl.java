package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.ContentFollow;
import com.promanage.service.entity.Subscription;
import com.promanage.service.mapper.ContentFollowMapper;
import com.promanage.service.mapper.SubscriptionMapper;
import com.promanage.service.ISubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

/**
 * 订阅服务实现类
 * <p>
 * 基于 MyBatis Plus 的数据库持久化实现。
 * 包含套餐订阅管理（Subscription）和内容关注管理（ContentFollow）。
 * </p>
 *
 * @author ProManage Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements ISubscriptionService {

    private static final Set<String> VALID_TARGET_TYPES = Set.of("PROJECT", "DOCUMENT");

    private final SubscriptionMapper subscriptionMapper;
    private final ContentFollowMapper contentFollowMapper;

    // ========== Plan Subscription Methods ==========

    @Override
    public List<Subscription> listSubscriptions(final Long userId) {
        final LambdaQueryWrapper<Subscription> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(Subscription::getUserId, userId);
        }
        wrapper.orderByDesc(Subscription::getId);
        return subscriptionMapper.selectList(wrapper);
    }

    @Override
    public Subscription createSubscription(final Subscription subscription) {
        subscriptionMapper.insert(subscription);
        return subscription;
    }

    @Override
    public Subscription updateSubscription(final Long id, final Subscription subscription, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        final Subscription existing = subscriptionMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订阅不存在");
        }
        if (existing.getUserId() != null && !userId.equals(existing.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权修改该订阅");
        }
        existing.setPlan(subscription.getPlan());
        existing.setStatus(subscription.getStatus());
        existing.setAutoRenew(subscription.getAutoRenew());
        existing.setStartAt(subscription.getStartAt());
        existing.setEndAt(subscription.getEndAt());
        subscriptionMapper.updateById(existing);
        return existing;
    }

    @Override
    public void deleteSubscription(final Long id, final Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        final Subscription existing = subscriptionMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订阅不存在");
        }
        if (existing.getUserId() != null && !userId.equals(existing.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权删除该订阅");
        }
        existing.setDeleted(true);
        existing.setDeletedBy(userId);
        subscriptionMapper.updateById(existing);
    }

    // ========== Content Follow Methods ==========

    @Override
    public ContentFollow follow(final Long userId, final String targetType, final Long targetId) {
        validateTargetType(targetType);

        // Check for existing active follow (idempotent)
        final int existing = contentFollowMapper.countByUserAndTarget(userId, targetType, targetId);
        if (existing > 0) {
            log.debug("User {} already follows {} {}, returning existing", userId, targetType, targetId);
            return findExistingFollow(userId, targetType, targetId);
        }

        // Create new follow record (previous follows that were soft-deleted remain as historical records)
        final ContentFollow follow = new ContentFollow();
        follow.setUserId(userId);
        follow.setTargetType(targetType);
        follow.setTargetId(targetId);
        follow.setCreatorId(userId);
        contentFollowMapper.insert(follow);
        log.info("Created follow: user={} target={}/{}", userId, targetType, targetId);
        return follow;
    }

    @Override
    public void unfollow(final Long userId, final String targetType, final Long targetId) {
        validateTargetType(targetType);

        final ContentFollow existing = findExistingFollow(userId, targetType, targetId);
        if (existing == null) {
            log.debug("No active follow to unfollow: user={} target={}/{}", userId, targetType, targetId);
            return;
        }

        existing.setDeleted(true);
        existing.setDeletedBy(userId);
        contentFollowMapper.updateById(existing);
        log.info("Unfollowed: user={} target={}/{}", userId, targetType, targetId);
    }

    @Override
    public List<ContentFollow> listFollows(final Long userId) {
        return contentFollowMapper.findByUserId(userId);
    }

    @Override
    public List<Long> listFollowedTargetIds(final Long userId, final String targetType) {
        validateTargetType(targetType);
        return contentFollowMapper.findTargetIdsByUserIdAndType(userId, targetType);
    }

    @Override
    public boolean isFollowing(final Long userId, final String targetType, final Long targetId) {
        validateTargetType(targetType);
        return contentFollowMapper.countByUserAndTarget(userId, targetType, targetId) > 0;
    }

    // ========== Private Helpers ==========

    private void validateTargetType(final String targetType) {
        if (targetType == null || !VALID_TARGET_TYPES.contains(targetType)) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "无效的目标类型，支持: PROJECT, DOCUMENT");
        }
    }

    private ContentFollow findExistingFollow(final Long userId, final String targetType, final Long targetId) {
        final LambdaQueryWrapper<ContentFollow> wrapper = new LambdaQueryWrapper<ContentFollow>()
                .eq(ContentFollow::getUserId, userId)
                .eq(ContentFollow::getTargetType, targetType)
                .eq(ContentFollow::getTargetId, targetId)
                .eq(ContentFollow::getDeleted, false);
        return contentFollowMapper.selectOne(wrapper);
    }
}
