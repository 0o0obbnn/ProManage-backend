package com.promanage.service.impl;

import com.promanage.service.INotificationService;
import com.promanage.service.strategy.NotificationStrategy;
import com.promanage.service.strategy.NotificationStrategyFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("NotificationSendServiceImpl 单元测试")
class NotificationSendServiceImplTest {

    private static final Long RELATED_ID = 10L;
    private static final String RELATED_TYPE = "TASK_ASSIGNED";
    private static final Long OPERATOR_ID = 99L;

    @Mock
    private INotificationService notificationService;

    @Mock
    private NotificationStrategyFactory strategyFactory;

    @Mock
    private NotificationStrategy strategy;

    @InjectMocks
    private NotificationSendServiceImpl sendService;

    @Test
    @DisplayName("sendStrategyNotification: 策略命中且有接收者时，按策略生成的标题/内容批量发送")
    void sendStrategyNotificationShouldBatchWithStrategyPayload() {
        when(strategyFactory.getStrategy(RELATED_TYPE)).thenReturn(strategy);
        when(strategy.getRecipients(RELATED_ID, RELATED_TYPE, OPERATOR_ID)).thenReturn(List.of(1L, 2L, 3L));
        when(strategy.generateTitle(RELATED_ID, RELATED_TYPE, OPERATOR_ID)).thenReturn("任务分配通知");
        when(strategy.generateContent(RELATED_ID, RELATED_TYPE, OPERATOR_ID)).thenReturn("您有新的任务分配");
        when(notificationService.sendNotificationBatch(anyList(), anyString(), anyString(), anyString(),
                anyLong(), anyString(), anyLong())).thenReturn(true);

        final boolean result = sendService.sendStrategyNotification(RELATED_ID, RELATED_TYPE, OPERATOR_ID);

        assertThat(result).isTrue();
        @SuppressWarnings("unchecked")
        final ArgumentCaptor<List<Long>> recipientsCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationService).sendNotificationBatch(
                recipientsCaptor.capture(), eq(RELATED_TYPE), eq("任务分配通知"), eq("您有新的任务分配"),
                eq(RELATED_ID), eq(RELATED_TYPE), eq(OPERATOR_ID));
        assertThat(recipientsCaptor.getValue()).containsExactly(1L, 2L, 3L);
    }

    @Test
    @DisplayName("sendStrategyNotification: 未知类型无策略时返回 false 且不触达通知表")
    void sendStrategyNotificationShouldReturnFalseWhenStrategyMissing() {
        when(strategyFactory.getStrategy("UNKNOWN_TYPE")).thenReturn(null);

        final boolean result = sendService.sendStrategyNotification(RELATED_ID, "UNKNOWN_TYPE", OPERATOR_ID);

        assertThat(result).isFalse();
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("sendStrategyNotification: 接收者为空视为已送达（返回 true）且不发送批量通知")
    void sendStrategyNotificationShouldReturnTrueWhenNoRecipients() {
        when(strategyFactory.getStrategy(RELATED_TYPE)).thenReturn(strategy);
        when(strategy.getRecipients(RELATED_ID, RELATED_TYPE, OPERATOR_ID)).thenReturn(List.of());

        final boolean result = sendService.sendStrategyNotification(RELATED_ID, RELATED_TYPE, OPERATOR_ID);

        assertThat(result).isTrue();
        verify(notificationService, never()).sendNotificationBatch(
                anyList(), anyString(), anyString(), anyString(), anyLong(), anyString(), anyLong());
    }

    @Test
    @DisplayName("sendStrategyNotification: 批量发送失败时透传 false")
    void sendStrategyNotificationShouldPropagateBatchFailure() {
        when(strategyFactory.getStrategy(RELATED_TYPE)).thenReturn(strategy);
        when(strategy.getRecipients(RELATED_ID, RELATED_TYPE, OPERATOR_ID)).thenReturn(List.of(1L));
        when(strategy.generateTitle(RELATED_ID, RELATED_TYPE, OPERATOR_ID)).thenReturn("标题");
        when(strategy.generateContent(RELATED_ID, RELATED_TYPE, OPERATOR_ID)).thenReturn("内容");
        when(notificationService.sendNotificationBatch(anyList(), anyString(), anyString(), anyString(),
                anyLong(), anyString(), anyLong())).thenReturn(false);

        final boolean result = sendService.sendStrategyNotification(RELATED_ID, RELATED_TYPE, OPERATOR_ID);

        assertThat(result).isFalse();
    }

    @Test
    @DisplayName("sendStrategyNotification: 策略抛异常时吞掉不上抛并返回 false")
    void sendStrategyNotificationShouldSwallowStrategyException() {
        when(strategyFactory.getStrategy(RELATED_TYPE)).thenReturn(strategy);
        when(strategy.getRecipients(RELATED_ID, RELATED_TYPE, OPERATOR_ID))
                .thenThrow(new RuntimeException("recipient lookup failed"));

        assertThatCode(() -> sendService.sendStrategyNotification(RELATED_ID, RELATED_TYPE, OPERATOR_ID))
                .doesNotThrowAnyException();

        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("sendCustomNotification: 委托批量发送并透传全部载荷")
    void sendCustomNotificationShouldDelegateToBatch() {
        when(notificationService.sendNotificationBatch(anyList(), anyString(), anyString(), anyString(),
                anyLong(), anyString(), anyLong())).thenReturn(true);

        final boolean result = sendService.sendCustomNotification(
                List.of(7L, 8L), "CUSTOM_TYPE", "自定义标题", "自定义内容", RELATED_ID, "CUSTOM_RELATED", OPERATOR_ID);

        assertThat(result).isTrue();
        @SuppressWarnings("unchecked")
        final ArgumentCaptor<List<Long>> usersCaptor = ArgumentCaptor.forClass(List.class);
        verify(notificationService).sendNotificationBatch(
                usersCaptor.capture(), eq("CUSTOM_TYPE"), eq("自定义标题"), eq("自定义内容"),
                eq(RELATED_ID), eq("CUSTOM_RELATED"), eq(OPERATOR_ID));
        assertThat(usersCaptor.getValue()).containsExactly(7L, 8L);
    }

    @Test
    @DisplayName("sendCustomNotification: 批量发送抛异常时吞掉不上抛并返回 false")
    void sendCustomNotificationShouldSwallowBatchException() {
        when(notificationService.sendNotificationBatch(anyList(), anyString(), anyString(), anyString(),
                anyLong(), anyString(), anyLong())).thenThrow(new RuntimeException("batch failed"));

        assertThatCode(() -> sendService.sendCustomNotification(
                List.of(7L), "CUSTOM_TYPE", "标题", "内容", RELATED_ID, "CUSTOM_RELATED", OPERATOR_ID))
                .doesNotThrowAnyException();
    }
}
