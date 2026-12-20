package com.promanage.service.impl;

import com.promanage.common.exception.BusinessException;
import com.promanage.service.dto.request.CreateWebhookRequest;
import com.promanage.service.dto.request.UpdateWebhookRequest;
import com.promanage.service.entity.Webhook;
import com.promanage.service.mapper.WebhookMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebhookServiceImpl 单元测试")
class WebhookServiceImplTest {

    private static final Long ORG_ID = 1L;
    private static final Long OPERATOR_ID = 9L;

    @Mock
    private WebhookMapper webhookMapper;

    @InjectMocks
    private WebhookServiceImpl webhookService;

    private Webhook webhook(final Long id, final Long orgId, final Integer status, final String events) {
        final Webhook w = new Webhook();
        w.setId(id);
        w.setOrganizationId(orgId);
        w.setStatus(status);
        w.setEvents(events);
        return w;
    }

    @Test
    @DisplayName("create：默认 events=* 且初始状态为启用")
    void shouldCreateWithDefaults() {
        final CreateWebhookRequest request = new CreateWebhookRequest();
        request.setName("CI 通知");
        request.setUrl("https://example.com/hook");

        webhookService.create(ORG_ID, OPERATOR_ID, request);

        final ArgumentCaptor<Webhook> captor = ArgumentCaptor.forClass(Webhook.class);
        verify(webhookMapper).insert(captor.capture());
        final Webhook saved = captor.getValue();
        assertThat(saved.getOrganizationId()).isEqualTo(ORG_ID);
        assertThat(saved.getEvents()).isEqualTo("*");
        assertThat(saved.getStatus()).isEqualTo(Webhook.STATUS_ENABLED);
        assertThat(saved.getCreatorId()).isEqualTo(OPERATOR_ID);
    }

    @Test
    @DisplayName("update：DISABLED 文本映射为停用状态")
    void shouldMapStatusTextOnUpdate() {
        when(webhookMapper.selectById(5L)).thenReturn(webhook(5L, ORG_ID, Webhook.STATUS_ENABLED, "*"));

        final UpdateWebhookRequest request = new UpdateWebhookRequest();
        request.setStatus("DISABLED");
        final Webhook updated = webhookService.update(ORG_ID, 5L, OPERATOR_ID, request);

        assertThat(updated.getStatus()).isEqualTo(Webhook.STATUS_DISABLED);
        assertThat(updated.getUpdaterId()).isEqualTo(OPERATOR_ID);
        verify(webhookMapper).updateById(updated);
    }

    @Test
    @DisplayName("update：跨组织 Webhook 拒绝（403 语义）")
    void shouldRejectUpdateForOtherOrganization() {
        when(webhookMapper.selectById(5L)).thenReturn(webhook(5L, 2L, Webhook.STATUS_ENABLED, "*"));

        assertThatThrownBy(() -> webhookService.update(ORG_ID, 5L, OPERATOR_ID, new UpdateWebhookRequest()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权操作其他组织");
    }

    @Test
    @DisplayName("update：不存在的 Webhook 抛 NOT_FOUND")
    void shouldRejectUpdateWhenMissing() {
        when(webhookMapper.selectById(99L)).thenReturn(null);

        assertThatThrownBy(() -> webhookService.update(ORG_ID, 99L, OPERATOR_ID, new UpdateWebhookRequest()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("不存在");
    }

    @Test
    @DisplayName("delete：跨组织删除拒绝")
    void shouldRejectDeleteForOtherOrganization() {
        when(webhookMapper.selectById(5L)).thenReturn(webhook(5L, 2L, Webhook.STATUS_ENABLED, "*"));

        assertThatThrownBy(() -> webhookService.delete(ORG_ID, 5L, OPERATOR_ID))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("无权操作其他组织");
    }

    @Test
    @DisplayName("listEnabledForEvent：通配与精确事件匹配（状态过滤由 SQL 条件承担，不在此层重复）")
    void shouldFilterByEventSubscription() {
        when(webhookMapper.selectList(any())).thenReturn(List.of(
                webhook(1L, ORG_ID, Webhook.STATUS_ENABLED, "*"),
                webhook(2L, ORG_ID, Webhook.STATUS_ENABLED, "task.created,task.updated"),
                webhook(3L, ORG_ID, Webhook.STATUS_ENABLED, "document.created")
        ));

        final List<Webhook> matched = webhookService.listEnabledForEvent(ORG_ID, "task.created");

        assertThat(matched).extracting(Webhook::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("subscribes：空表与空白视为通配")
    void subscribesShouldTreatBlankAsWildcard() {
        assertThat(WebhookServiceImpl.subscribes(null, "task.created")).isTrue();
        assertThat(WebhookServiceImpl.subscribes("  ", "task.created")).isTrue();
        assertThat(WebhookServiceImpl.subscribes("task.created", "task.created")).isTrue();
        assertThat(WebhookServiceImpl.subscribes("task.created", "task.deleted")).isFalse();
    }
}
