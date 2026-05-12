package com.promanage.service.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.Subscription;
import com.promanage.service.mapper.SubscriptionMapper;
import com.promanage.service.service.ISubscriptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 订阅服务实现类
 * <p>
 * 基于 MyBatis Plus 的数据库持久化实现
 * </p>
 *
 * @author ProManage Team
 */
@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements ISubscriptionService {

    private final SubscriptionMapper subscriptionMapper;

    @Override
    public List<Subscription> listSubscriptions(Long userId) {
        LambdaQueryWrapper<Subscription> wrapper = new LambdaQueryWrapper<>();
        if (userId != null) {
            wrapper.eq(Subscription::getUserId, userId);
        }
        wrapper.orderByDesc(Subscription::getId);
        return subscriptionMapper.selectList(wrapper);
    }

    @Override
    public Subscription createSubscription(Subscription subscription) {
        subscriptionMapper.insert(subscription);
        return subscription;
    }

    @Override
    public Subscription updateSubscription(Long id, Subscription subscription) {
        Subscription existing = subscriptionMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订阅不存在");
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
    public void deleteSubscription(Long id, Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "用户未登录");
        }
        Subscription existing = subscriptionMapper.selectById(id);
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
}
