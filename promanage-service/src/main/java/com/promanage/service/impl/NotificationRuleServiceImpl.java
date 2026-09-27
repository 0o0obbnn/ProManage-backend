package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.INotificationRuleService;
import com.promanage.service.entity.NotificationRule;
import com.promanage.service.mapper.NotificationRuleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Notification rule configuration service implementation.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationRuleServiceImpl implements INotificationRuleService {

    private static final String CHANNEL_IN_APP = "IN_APP";
    private static final String DIGEST_MODE_INSTANT = "INSTANT";
    private static final int DIGEST_WINDOW_INSTANT = 0;

    private final NotificationRuleMapper notificationRuleMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NotificationRule createRule(Long userId, String eventType, String channel, String digestMode, Integer digestWindowMinutes) {
        // Check for duplicate
        LambdaQueryWrapper<NotificationRule> dupCheck = new LambdaQueryWrapper<NotificationRule>()
                .eq(NotificationRule::getUserId, userId)
                .eq(NotificationRule::getEventType, eventType)
                .eq(NotificationRule::getChannel, channel);
        NotificationRule existing = notificationRuleMapper.selectOne(dupCheck);
        if (existing != null) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "Rule already exists for user=" + userId + ", eventType=" + eventType + ", channel=" + channel);
        }

        NotificationRule rule = new NotificationRule();
        rule.setUserId(userId);
        rule.setEventType(eventType);
        rule.setChannel(channel);
        rule.setEnabled(true);
        applyDigestPreference(rule, digestMode, digestWindowMinutes);
        notificationRuleMapper.insert(rule);

        log.info("Notification rule created: userId={}, eventType={}, channel={}", userId, eventType, channel);
        return rule;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NotificationRule updateRule(Long ruleId, Long userId, Boolean enabled, String channel, String digestMode, Integer digestWindowMinutes) {
        NotificationRule rule = notificationRuleMapper.selectById(ruleId);
        if (rule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Notification rule not found: " + ruleId);
        }
        if (!rule.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "Cannot modify another user's notification rule");
        }

        if (enabled != null) {
            rule.setEnabled(enabled);
        }
        if (channel != null) {
            rule.setChannel(channel);
        }
        if (digestMode != null || digestWindowMinutes != null) {
            applyDigestPreference(rule, digestMode, digestWindowMinutes);
        }
        notificationRuleMapper.updateById(rule);

        log.info("Notification rule updated: ruleId={}, userId={}", ruleId, userId);
        return rule;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRule(Long ruleId, Long userId) {
        NotificationRule rule = notificationRuleMapper.selectById(ruleId);
        if (rule == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Notification rule not found: " + ruleId);
        }
        if (!rule.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "Cannot delete another user's notification rule");
        }

        notificationRuleMapper.deleteById(ruleId);
        log.info("Notification rule deleted: ruleId={}, userId={}", ruleId, userId);
    }

    @Override
    public List<NotificationRule> getUserRules(Long userId) {
        LambdaQueryWrapper<NotificationRule> query = new LambdaQueryWrapper<NotificationRule>()
                .eq(NotificationRule::getUserId, userId)
                .orderByAsc(NotificationRule::getEventType)
                .orderByAsc(NotificationRule::getChannel);
        return notificationRuleMapper.selectList(query);
    }

    @Override
    public boolean isNotificationEnabled(Long userId, String eventType) {
        // Look for an IN_APP rule matching the user and event type
        LambdaQueryWrapper<NotificationRule> query = new LambdaQueryWrapper<NotificationRule>()
                .eq(NotificationRule::getUserId, userId)
                .eq(NotificationRule::getEventType, eventType)
                .eq(NotificationRule::getChannel, CHANNEL_IN_APP);
        NotificationRule rule = notificationRuleMapper.selectOne(query);

        // If no explicit rule exists, notifications are enabled by default
        if (rule == null) {
            return true;
        }
        return rule.getEnabled();
    }

    @Override
    public List<NotificationRule> getEnabledRules(Long userId, String eventType) {
        LambdaQueryWrapper<NotificationRule> query = new LambdaQueryWrapper<NotificationRule>()
                .eq(NotificationRule::getUserId, userId)
                .eq(NotificationRule::getEventType, eventType)
                .eq(NotificationRule::getEnabled, true);
        return notificationRuleMapper.selectList(query);
    }

    @Override
    public String getDigestMode(Long userId, String eventType) {
        NotificationRule inAppRule = getInAppRule(userId, eventType);
        if (inAppRule == null || inAppRule.getDigestMode() == null) {
            return DIGEST_MODE_INSTANT;
        }
        return inAppRule.getDigestMode();
    }

    @Override
    public int getDigestWindowMinutes(Long userId, String eventType) {
        NotificationRule inAppRule = getInAppRule(userId, eventType);
        if (inAppRule == null || inAppRule.getDigestWindowMinutes() == null) {
            return DIGEST_WINDOW_INSTANT;
        }
        return Math.max(inAppRule.getDigestWindowMinutes(), DIGEST_WINDOW_INSTANT);
    }

    private NotificationRule getInAppRule(Long userId, String eventType) {
        LambdaQueryWrapper<NotificationRule> query = new LambdaQueryWrapper<NotificationRule>()
                .eq(NotificationRule::getUserId, userId)
                .eq(NotificationRule::getEventType, eventType)
                .eq(NotificationRule::getChannel, CHANNEL_IN_APP);
        return notificationRuleMapper.selectOne(query);
    }

    private void applyDigestPreference(NotificationRule rule, String digestMode, Integer digestWindowMinutes) {
        String normalizedMode = digestMode == null ? DIGEST_MODE_INSTANT : digestMode.trim().toUpperCase();
        switch (normalizedMode) {
            case "INSTANT" -> {
                rule.setDigestMode(DIGEST_MODE_INSTANT);
                rule.setDigestWindowMinutes(DIGEST_WINDOW_INSTANT);
            }
            case "DIGEST_15M" -> {
                rule.setDigestMode("DIGEST_15M");
                rule.setDigestWindowMinutes(digestWindowMinutes != null ? digestWindowMinutes : 15);
            }
            case "DIGEST_1H" -> {
                rule.setDigestMode("DIGEST_1H");
                rule.setDigestWindowMinutes(digestWindowMinutes != null ? digestWindowMinutes : 60);
            }
            case "DIGEST_1D" -> {
                rule.setDigestMode("DIGEST_1D");
                rule.setDigestWindowMinutes(digestWindowMinutes != null ? digestWindowMinutes : 1440);
            }
            default -> throw new BusinessException(ResultCode.PARAM_ERROR, "digestMode不合法");
        }
    }
}
