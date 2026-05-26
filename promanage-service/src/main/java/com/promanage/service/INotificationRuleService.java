package com.promanage.service;

import com.promanage.service.entity.NotificationRule;

import java.util.List;

/**
 * Notification rule configuration service.
 * Allows users to control which event types generate notifications and through which channels.
 */
public interface INotificationRuleService {

    /**
     * Create a new notification rule for a user.
     *
     * @param userId    rule owner
     * @param eventType event type code (e.g. TASK_ASSIGNED)
     * @param channel   notification channel (IN_APP, EMAIL, WEBHOOK)
     * @return the created rule
     */
    NotificationRule createRule(Long userId, String eventType, String channel, String digestMode, Integer digestWindowMinutes);

    /**
     * Update an existing rule.
     *
     * @param ruleId  rule ID
     * @param userId  rule owner (for ownership check)
     * @param enabled whether the rule is active
     * @param channel notification channel (may be null to keep current)
     * @return the updated rule
     */
    NotificationRule updateRule(Long ruleId, Long userId, Boolean enabled, String channel, String digestMode, Integer digestWindowMinutes);

    /**
     * Delete a rule.
     *
     * @param ruleId rule ID
     * @param userId rule owner (for ownership check)
     */
    void deleteRule(Long ruleId, Long userId);

    /**
     * Get all rules for a user.
     *
     * @param userId user ID
     * @return list of rules
     */
    List<NotificationRule> getUserRules(Long userId);

    /**
     * Check whether a specific notification type is enabled for a user.
     * Returns true when no explicit rule exists (default: notifications enabled).
     *
     * @param userId    user ID
     * @param eventType event type code
     * @return true if the notification should be sent
     */
    boolean isNotificationEnabled(Long userId, String eventType);

    /**
     * Find all enabled rules for a user and event type, across all channels.
     *
     * @param userId    user ID
     * @param eventType event type code
     * @return list of matching enabled rules
     */
    List<NotificationRule> getEnabledRules(Long userId, String eventType);

    /**
     * 获取用户某事件的摘要模式，默认 INSTANT。
     */
    String getDigestMode(Long userId, String eventType);

    /**
     * 获取用户某事件的摘要窗口分钟数，默认 0。
     */
    int getDigestWindowMinutes(Long userId, String eventType);
}
