package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.entity.NotificationRule;
import com.promanage.service.mapper.NotificationRuleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for NotificationRuleServiceImpl
 */
@ExtendWith(MockitoExtension.class)
class NotificationRuleServiceImplTest {

    @Mock
    private NotificationRuleMapper notificationRuleMapper;

    @InjectMocks
    private NotificationRuleServiceImpl notificationRuleService;

    private NotificationRule testRule;

    @BeforeEach
    void setUp() {
        testRule = new NotificationRule();
        testRule.setId(1L);
        testRule.setUserId(100L);
        testRule.setEventType("TASK_ASSIGNED");
        testRule.setChannel("IN_APP");
        testRule.setEnabled(true);
        testRule.setDigestMode("INSTANT");
        testRule.setDigestWindowMinutes(0);
    }

    @Test
    @DisplayName("createRule succeeds when no duplicate exists")
    void createRule_noDuplicate_returnsRule() {
        when(notificationRuleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(notificationRuleMapper.insert((NotificationRule) any())).thenReturn(1);

        NotificationRule result = notificationRuleService.createRule(100L, "TASK_ASSIGNED", "IN_APP", null, null);

        assertThat(result).isNotNull();
        assertThat(result.getUserId()).isEqualTo(100L);
        assertThat(result.getEventType()).isEqualTo("TASK_ASSIGNED");
        assertThat(result.getChannel()).isEqualTo("IN_APP");
        assertThat(result.getEnabled()).isTrue();
        assertThat(result.getDigestMode()).isEqualTo("INSTANT");
        assertThat(result.getDigestWindowMinutes()).isEqualTo(0);
        verify(notificationRuleMapper).insert((NotificationRule) any());
    }

    @Test
    @DisplayName("createRule throws when duplicate rule exists")
    void createRule_duplicate_throws() {
        when(notificationRuleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(testRule);

        assertThatThrownBy(() -> notificationRuleService.createRule(100L, "TASK_ASSIGNED", "IN_APP", null, null))
                .isInstanceOf(BusinessException.class);
        verify(notificationRuleMapper, never()).insert((NotificationRule) any());
    }

    @Test
    @DisplayName("updateRule updates enabled and channel")
    void updateRule_existingRule_updatesFields() {
        when(notificationRuleMapper.selectById(1L)).thenReturn(testRule);
        when(notificationRuleMapper.updateById(any(NotificationRule.class))).thenReturn(1);

        NotificationRule result = notificationRuleService.updateRule(1L, 100L, false, "EMAIL", null, null);

        assertThat(result.getEnabled()).isFalse();
        assertThat(result.getChannel()).isEqualTo("EMAIL");
        verify(notificationRuleMapper).updateById(testRule);
    }

    @Test
    @DisplayName("updateRule throws when rule not found")
    void updateRule_notFound_throws() {
        when(notificationRuleMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> notificationRuleService.updateRule(99L, 100L, false, null, null, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("updateRule throws when user does not own the rule")
    void updateRule_wrongOwner_throws() {
        when(notificationRuleMapper.selectById(1L)).thenReturn(testRule);

        assertThatThrownBy(() -> notificationRuleService.updateRule(1L, 999L, false, null, null, null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("updateRule only updates enabled when channel is null")
    void updateRule_partialUpdate_enabledOnly() {
        when(notificationRuleMapper.selectById(1L)).thenReturn(testRule);
        when(notificationRuleMapper.updateById(any(NotificationRule.class))).thenReturn(1);

        NotificationRule result = notificationRuleService.updateRule(1L, 100L, false, null, null, null);

        assertThat(result.getEnabled()).isFalse();
        assertThat(result.getChannel()).isEqualTo("IN_APP"); // unchanged
    }

    @Test
    @DisplayName("createRule applies custom digest mode and window")
    void createRule_customDigest_appliesPreference() {
        when(notificationRuleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(notificationRuleMapper.insert((NotificationRule) any())).thenReturn(1);

        NotificationRule result = notificationRuleService.createRule(100L, "TASK_ASSIGNED", "IN_APP", "DIGEST_1H", null);

        assertThat(result.getDigestMode()).isEqualTo("DIGEST_1H");
        assertThat(result.getDigestWindowMinutes()).isEqualTo(60);
    }

    @Test
    @DisplayName("getDigestMode and getDigestWindowMinutes fallback to defaults when no in-app rule")
    void getDigestPreference_noInAppRule_usesDefault() {
        when(notificationRuleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        assertThat(notificationRuleService.getDigestMode(100L, "TASK_ASSIGNED")).isEqualTo("INSTANT");
        assertThat(notificationRuleService.getDigestWindowMinutes(100L, "TASK_ASSIGNED")).isEqualTo(0);
    }

    @Test
    @DisplayName("deleteRule deletes when rule exists and user owns it")
    void deleteRule_existingOwnedRule_deletes() {
        when(notificationRuleMapper.selectById(1L)).thenReturn(testRule);
        when(notificationRuleMapper.deleteById(1L)).thenReturn(1);

        notificationRuleService.deleteRule(1L, 100L);

        verify(notificationRuleMapper).deleteById(1L);
    }

    @Test
    @DisplayName("deleteRule throws when rule not found")
    void deleteRule_notFound_throws() {
        when(notificationRuleMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> notificationRuleService.deleteRule(99L, 100L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("deleteRule throws when user does not own the rule")
    void deleteRule_wrongOwner_throws() {
        when(notificationRuleMapper.selectById(1L)).thenReturn(testRule);

        assertThatThrownBy(() -> notificationRuleService.deleteRule(1L, 999L))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("getUserRules returns rules for the given user")
    void getUserRules_returnsRules() {
        NotificationRule rule2 = new NotificationRule();
        rule2.setId(2L);
        rule2.setUserId(100L);
        rule2.setEventType("DOCUMENT_UPDATED");
        rule2.setChannel("IN_APP");
        rule2.setEnabled(true);

        when(notificationRuleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(testRule, rule2));

        List<NotificationRule> rules = notificationRuleService.getUserRules(100L);

        assertThat(rules).hasSize(2);
        verify(notificationRuleMapper).selectList(any(LambdaQueryWrapper.class));
    }

    @Test
    @DisplayName("isNotificationEnabled returns true when no rule exists (default)")
    void isNotificationEnabled_noRule_returnsTrue() {
        when(notificationRuleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        boolean result = notificationRuleService.isNotificationEnabled(100L, "TASK_ASSIGNED");

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("isNotificationEnabled returns rule enabled value when rule exists")
    void isNotificationEnabled_ruleExists_returnsEnabled() {
        testRule.setEnabled(false);
        when(notificationRuleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(testRule);

        boolean result = notificationRuleService.isNotificationEnabled(100L, "TASK_ASSIGNED");

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("isNotificationEnabled returns true when rule is enabled")
    void isNotificationEnabled_ruleEnabled_returnsTrue() {
        when(notificationRuleMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(testRule);

        boolean result = notificationRuleService.isNotificationEnabled(100L, "TASK_ASSIGNED");

        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("getEnabledRules returns all enabled rules for a user and event type")
    void getEnabledRules_returnsMatchingRules() {
        NotificationRule emailRule = new NotificationRule();
        emailRule.setId(2L);
        emailRule.setUserId(100L);
        emailRule.setEventType("TASK_ASSIGNED");
        emailRule.setChannel("EMAIL");
        emailRule.setEnabled(true);

        when(notificationRuleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(testRule, emailRule));

        List<NotificationRule> rules = notificationRuleService.getEnabledRules(100L, "TASK_ASSIGNED");

        assertThat(rules).hasSize(2);
        assertThat(rules).extracting(NotificationRule::getChannel)
                .containsExactlyInAnyOrder("IN_APP", "EMAIL");
        verify(notificationRuleMapper).selectList(any(LambdaQueryWrapper.class));
    }

    @Test
    @DisplayName("getEnabledRules returns empty list when no rules match")
    void getEnabledRules_noMatchingRules_returnsEmpty() {
        when(notificationRuleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of());

        List<NotificationRule> rules = notificationRuleService.getEnabledRules(100L, "UNKNOWN_EVENT");

        assertThat(rules).isEmpty();
    }
}
