package com.promanage.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.service.INotificationRuleService;
import com.promanage.service.IWebSocketMessageService;
import com.promanage.service.dto.response.NotificationDigestDispatchCandidate;
import com.promanage.service.entity.Notification;
import com.promanage.service.entity.NotificationRule;
import com.promanage.service.mapper.NotificationMapper;
import com.promanage.service.notification.DeliveryResult;
import com.promanage.service.notification.NotificationDeliveryChannel;
import com.promanage.infrastructure.security.SecurityUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Notification service unit tests.
 * Covers in-app persistence, WebSocket push, and external delivery channel integration.
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationMapper notificationMapper;

    @Mock
    private IWebSocketMessageService webSocketMessageService;

    @Mock
    private INotificationRuleService notificationRuleService;

    // No delivery channels injected here -- legacy tests use @InjectMocks with empty list
    @InjectMocks
    private NotificationServiceImpl notificationService;

    private Notification testNotification;
    private MockedStatic<SecurityUtils> securityUtilsMockedStatic;

    @BeforeEach
    void setUp() {
        testNotification = new Notification();
        testNotification.setId(1L);
        testNotification.setUserId(100L);
        testNotification.setType("TASK_CREATED");
        testNotification.setTitle("测试通知");
        testNotification.setContent("这是一个测试通知");
        testNotification.setIsRead(false);
        testNotification.setCreateTime(LocalDateTime.now());
        testNotification.setUpdateTime(LocalDateTime.now());

        securityUtilsMockedStatic = mockStatic(SecurityUtils.class);
        securityUtilsMockedStatic.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(100L));
    }

    @AfterEach
    void tearDown() {
        securityUtilsMockedStatic.close();
    }

    // ========== Legacy in-app notification tests ==========

    @Test
    @DisplayName("sendNotification persists in-app notification successfully")
    void testSendNotification_Success() {
        Long userId = 100L;
        String type = "TASK_CREATED";
        String title = "测试通知";
        String content = "这是一个测试通知";

        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        boolean result = notificationService.sendNotification(userId, type, title, content);

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
    }

    @Test
    @DisplayName("sendNotification with related data persists successfully")
    void testSendNotificationWithRelatedData_Success() {
        Long userId = 100L;
        String type = "TASK_CREATED";
        String title = "测试通知";
        String content = "这是一个测试通知";

        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        boolean result = notificationService.sendNotification(userId, type, title, content,
                1L, "TASK", 1L);

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("getUserNotifications returns paginated results")
    void testGetUserNotifications_Success() {
        Long userId = 100L;
        int page = 1;
        int size = 10;
        Page<Notification> expectedPage = new Page<>(page, size);
        expectedPage.setRecords(Arrays.asList(testNotification));

        when(notificationMapper.selectPage(any(Page.class), any())).thenReturn(expectedPage);

        Page<Notification> result = notificationService.getUserNotifications(userId, page, size);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        verify(notificationMapper).selectPage(any(Page.class), any());
    }

    @Test
    @DisplayName("getUnreadCount returns correct count")
    void testGetUnreadCount_Success() {
        Long userId = 100L;
        int expectedCount = 5;

        when(notificationMapper.countUnreadByUserId(userId)).thenReturn(expectedCount);

        int result = notificationService.getUnreadCount(userId);

        assertEquals(expectedCount, result);
        verify(notificationMapper).countUnreadByUserId(userId);
    }

    @Test
    @DisplayName("markAsRead marks a single notification as read")
    void testMarkAsRead_Success() {
        Long notificationId = 1L;
        Long userId = 100L;

        when(notificationMapper.selectById(notificationId)).thenReturn(testNotification);
        when(notificationMapper.markAsRead(notificationId, userId)).thenReturn(1);

        boolean result = notificationService.markAsRead(notificationId, userId);

        assertTrue(result);
        verify(notificationMapper).markAsRead(notificationId, userId);
    }

    @Test
    @DisplayName("markAsReadBatch marks multiple notifications as read")
    void testMarkAsReadBatch_Success() {
        List<Long> notificationIds = Arrays.asList(1L, 2L);
        Long userId = 100L;

        when(notificationMapper.markAsReadBatch(notificationIds, userId)).thenReturn(2);

        boolean result = notificationService.markAsReadBatch(notificationIds, userId);

        assertTrue(result);
        verify(notificationMapper).markAsReadBatch(notificationIds, userId);
    }

    @Test
    @DisplayName("markAllAsRead marks all user notifications as read")
    void testMarkAllAsRead_Success() {
        Long userId = 100L;

        when(notificationMapper.markAllAsRead(userId)).thenReturn(5);

        boolean result = notificationService.markAllAsRead(userId);

        assertTrue(result);
        verify(notificationMapper).markAllAsRead(userId);
    }

    @Test
    @DisplayName("deleteNotification soft-deletes a notification")
    void testDeleteNotification_Success() {
        Long notificationId = 1L;
        Long userId = 100L;

        when(notificationMapper.selectById(notificationId)).thenReturn(testNotification);
        when(notificationMapper.deleteNotification(notificationId, userId)).thenReturn(1);

        boolean result = notificationService.deleteNotification(notificationId, userId);

        assertTrue(result);
        verify(notificationMapper).deleteNotification(notificationId, userId);
    }

    @Test
    @DisplayName("deleteNotificationBatch soft-deletes multiple notifications")
    void testDeleteNotificationBatch_Success() {
        List<Long> notificationIds = Arrays.asList(1L, 2L);
        Long userId = 100L;

        when(notificationMapper.deleteNotificationBatch(notificationIds, userId)).thenReturn(2);

        boolean result = notificationService.deleteNotificationBatch(notificationIds, userId);

        assertTrue(result);
        verify(notificationMapper).deleteNotificationBatch(notificationIds, userId);
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("getNotificationsByType returns filtered paginated results")
    void testGetNotificationsByType_Success() {
        Long userId = 100L;
        String type = "TASK_CREATED";
        int page = 1;
        int size = 10;
        Page<Notification> expectedPage = new Page<>(page, size);
        expectedPage.setRecords(Arrays.asList(testNotification));

        when(notificationMapper.selectPage(any(Page.class), any())).thenReturn(expectedPage);

        Page<Notification> result = notificationService.getNotificationsByType(userId, type, page, size);

        assertNotNull(result);
        assertEquals(1, result.getRecords().size());
        verify(notificationMapper).selectPage(any(Page.class), any());
    }

    @Test
    @DisplayName("getNotificationsByRelatedData returns matching notifications")
    void testGetNotificationsByRelatedData_Success() {
        Long relatedId = 1L;
        String relatedType = "TASK";
        Long userId = 100L;
        List<Notification> expectedNotifications = Arrays.asList(testNotification);

        when(notificationMapper.findByRelatedData(relatedId, relatedType, userId)).thenReturn(expectedNotifications);

        List<Notification> result = notificationService.getNotificationsByRelatedData(relatedId, relatedType, userId);

        assertNotNull(result);
        assertEquals(1, result.size());
        // SP-2 S9: userId 必须透传到 mapper,确保 SQL 按 user_id 过滤(防止跨用户越权)
        verify(notificationMapper).findByRelatedData(relatedId, relatedType, userId);
    }

    @Test
    @DisplayName("WebSocket failure does NOT prevent in-app notification creation")
    void testSendNotification_webSocketFailure_doesNotBlockInApp() {
        Long userId = 100L;
        String type = "TASK_CREATED";

        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);
        doThrow(new RuntimeException("WebSocket error")).when(webSocketMessageService)
                .sendNotificationToUser(anyLong(), anyString(), anyString(), any(), any());

        boolean result = notificationService.sendNotification(userId, type, "Title", "Content");

        assertTrue(result, "In-app notification must succeed even when WebSocket push fails");
        verify(notificationMapper).insert((Notification) any());
    }

    @Test
    @DisplayName("Notification suppressed by user rule returns true and does not insert")
    void testSendNotification_suppressedByRule() {
        Long userId = 100L;
        String type = "TASK_CREATED";

        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(false);

        boolean result = notificationService.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(notificationMapper, never()).insert((Notification) any());
    }

    @Test
    @DisplayName("Digest mode persists notification but skips immediate websocket and external dispatch")
    void testSendNotification_digestMode_persistsOnly() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationRuleService.getDigestMode(userId, type)).thenReturn("DIGEST_1H");
        when(notificationRuleService.getDigestWindowMinutes(userId, type)).thenReturn(60);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
        verify(webSocketMessageService, never())
                .sendNotificationToUser(anyLong(), anyString(), anyString(), any(), any());
        verify(notificationRuleService, never()).getEnabledRules(anyLong(), anyString());
        verify(channel, never()).deliver(anyLong(), anyString(), anyString());
    }

    @Test
    @DisplayName("dispatchDigestNotifications sends summary and marks digest as dispatched")
    void testDispatchDigestNotifications_sendsAndMarks() {
        NotificationDigestDispatchCandidate candidate = new NotificationDigestDispatchCandidate();
        candidate.setUserId(100L);
        candidate.setEventType("TASK_CREATED");
        candidate.setDigestMode("DIGEST_1H");
        candidate.setDigestWindowMinutes(60);
        candidate.setPendingCount(3L);
        candidate.setLastCreateTime(LocalDateTime.now());

        when(notificationMapper.findDispatchableDigestCandidates()).thenReturn(List.of(candidate));
        when(notificationMapper.markDigestDispatched(eq(100L), eq("TASK_CREATED"), any(LocalDateTime.class)))
                .thenReturn(3);

        notificationService.dispatchDigestNotificationsNow();

        verify(webSocketMessageService).sendNotificationToUser(
                eq(100L), eq("通知摘要"), contains("3 条 TASK_CREATED"), isNull(), eq("DIGEST"));
        verify(notificationMapper).markDigestDispatched(eq(100L), eq("TASK_CREATED"), any(LocalDateTime.class));
    }

    // ========== External delivery channel tests ==========

    @Test
    @DisplayName("sendNotification dispatches to external channel when rule exists")
    void testSendNotification_dispatchesToExternalChannel() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("EMAIL");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule emailRule = new NotificationRule();
        emailRule.setChannel("EMAIL");
        emailRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(emailRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.success("EMAIL", 50));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
        verify(channel).deliver(eq(userId), eq("Title"), eq("Content"));
    }

    @Test
    @DisplayName("sendNotification does NOT dispatch when no external rule matches")
    void testSendNotification_noExternalDispatchWithoutRule() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        lenient().when(channel.getChannelName()).thenReturn("EMAIL");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(Collections.emptyList());

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(channel, never()).deliver(any(), anyString(), anyString());
    }

    @Test
    @DisplayName("FAILED external delivery does NOT prevent in-app notification creation")
    void testSendNotification_failedExternalDelivery_doesNotBlockInApp() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("EMAIL");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule emailRule = new NotificationRule();
        emailRule.setChannel("EMAIL");
        emailRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(emailRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.failure("EMAIL", "SMTP connection refused", 100));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result, "In-app notification must succeed even when external delivery fails");
        verify(notificationMapper).insert((Notification) any());
        verify(channel).deliver(eq(userId), eq("Title"), eq("Content"));
    }

    @Test
    @DisplayName("Exception thrown by delivery channel does NOT prevent in-app notification creation")
    void testSendNotification_exceptionInDeliveryChannel_doesNotBlockInApp() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("WEBHOOK");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule webhookRule = new NotificationRule();
        webhookRule.setChannel("WEBHOOK");
        webhookRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(webhookRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenThrow(new RuntimeException("Connection timeout"));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result, "In-app notification must succeed even when delivery channel throws");
        verify(notificationMapper).insert((Notification) any());
    }

    @Test
    @DisplayName("sendNotification works with no delivery channels configured")
    void testSendNotification_noDeliveryChannelsConfigured() {
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, Collections.emptyList()
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
    }

    @Test
    @DisplayName("sendNotification works with null delivery channels list")
    void testSendNotification_nullDeliveryChannels() {
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, null
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
    }

    // ========== Slack delivery channel tests ==========

    @Test
    @DisplayName("sendNotification dispatches to Slack when rule exists")
    void testSendNotification_dispatchesToSlack() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("SLACK");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule slackRule = new NotificationRule();
        slackRule.setChannel("SLACK");
        slackRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(slackRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.success("SLACK", 50));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
        verify(channel).deliver(eq(userId), eq("Title"), eq("Content"));
    }

    @Test
    @DisplayName("FAILED Slack delivery does NOT prevent in-app notification creation")
    void testSendNotification_failedSlackDelivery_doesNotBlockInApp() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("SLACK");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule slackRule = new NotificationRule();
        slackRule.setChannel("SLACK");
        slackRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(slackRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.failure("SLACK", "Slack API error", 100));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result, "In-app notification must succeed even when Slack delivery fails");
        verify(notificationMapper).insert((Notification) any());
        verify(channel).deliver(eq(userId), eq("Title"), eq("Content"));
    }

    @Test
    @DisplayName("Exception thrown by Slack channel does NOT prevent in-app notification creation")
    void testSendNotification_exceptionInSlackChannel_doesNotBlockInApp() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("SLACK");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule slackRule = new NotificationRule();
        slackRule.setChannel("SLACK");
        slackRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(slackRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenThrow(new RuntimeException("Slack connection timeout"));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result, "In-app notification must succeed even when Slack channel throws");
        verify(notificationMapper).insert((Notification) any());
    }

    // ========== Teams delivery channel tests ==========

    @Test
    @DisplayName("sendNotification dispatches to Teams when rule exists")
    void testSendNotification_dispatchesToTeams() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("TEAMS");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule teamsRule = new NotificationRule();
        teamsRule.setChannel("TEAMS");
        teamsRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(teamsRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.success("TEAMS", 50));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(notificationMapper).insert((Notification) any());
        verify(channel).deliver(eq(userId), eq("Title"), eq("Content"));
    }

    @Test
    @DisplayName("FAILED Teams delivery does NOT prevent in-app notification creation")
    void testSendNotification_failedTeamsDelivery_doesNotBlockInApp() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("TEAMS");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule teamsRule = new NotificationRule();
        teamsRule.setChannel("TEAMS");
        teamsRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(teamsRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.failure("TEAMS", "Teams API error", 100));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result, "In-app notification must succeed even when Teams delivery fails");
        verify(notificationMapper).insert((Notification) any());
        verify(channel).deliver(eq(userId), eq("Title"), eq("Content"));
    }

    @Test
    @DisplayName("Exception thrown by Teams channel does NOT prevent in-app notification creation")
    void testSendNotification_exceptionInTeamsChannel_doesNotBlockInApp() {
        NotificationDeliveryChannel channel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService, List.of(channel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(channel.getChannelName()).thenReturn("TEAMS");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule teamsRule = new NotificationRule();
        teamsRule.setChannel("TEAMS");
        teamsRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(List.of(teamsRule));
        when(channel.deliver(eq(userId), anyString(), anyString()))
                .thenThrow(new RuntimeException("Teams connection timeout"));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result, "In-app notification must succeed even when Teams channel throws");
        verify(notificationMapper).insert((Notification) any());
    }

    @Test
    @DisplayName("sendNotification does NOT dispatch Slack/Teams when no rule matches")
    void testSendNotification_noDispatchWithoutSlackTeamsRule() {
        NotificationDeliveryChannel slackChannel = mock(NotificationDeliveryChannel.class);
        NotificationDeliveryChannel teamsChannel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService,
                List.of(slackChannel, teamsChannel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        lenient().when(slackChannel.getChannelName()).thenReturn("SLACK");
        lenient().when(teamsChannel.getChannelName()).thenReturn("TEAMS");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);
        when(notificationRuleService.getEnabledRules(userId, type)).thenReturn(Collections.emptyList());

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(slackChannel, never()).deliver(any(), anyString(), anyString());
        verify(teamsChannel, never()).deliver(any(), anyString(), anyString());
    }

    @Test
    @DisplayName("Multiple channels (Slack + Teams) can be dispatched in one notification")
    void testSendNotification_multipleChannels_slackAndTeams() {
        NotificationDeliveryChannel slackChannel = mock(NotificationDeliveryChannel.class);
        NotificationDeliveryChannel teamsChannel = mock(NotificationDeliveryChannel.class);
        NotificationServiceImpl svc = new NotificationServiceImpl(
                notificationMapper, webSocketMessageService, notificationRuleService,
                List.of(slackChannel, teamsChannel)
        );

        Long userId = 100L;
        String type = "TASK_CREATED";

        when(slackChannel.getChannelName()).thenReturn("SLACK");
        when(teamsChannel.getChannelName()).thenReturn("TEAMS");
        when(notificationRuleService.isNotificationEnabled(userId, type)).thenReturn(true);
        when(notificationMapper.insert((Notification) any())).thenReturn(1);

        NotificationRule slackRule = new NotificationRule();
        slackRule.setChannel("SLACK");
        slackRule.setEnabled(true);
        NotificationRule teamsRule = new NotificationRule();
        teamsRule.setChannel("TEAMS");
        teamsRule.setEnabled(true);
        when(notificationRuleService.getEnabledRules(userId, type))
                .thenReturn(List.of(slackRule, teamsRule));
        when(slackChannel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.success("SLACK", 50));
        when(teamsChannel.deliver(eq(userId), anyString(), anyString()))
                .thenReturn(DeliveryResult.success("TEAMS", 60));

        boolean result = svc.sendNotification(userId, type, "Title", "Content");

        assertTrue(result);
        verify(slackChannel).deliver(eq(userId), eq("Title"), eq("Content"));
        verify(teamsChannel).deliver(eq(userId), eq("Title"), eq("Content"));
    }
}
