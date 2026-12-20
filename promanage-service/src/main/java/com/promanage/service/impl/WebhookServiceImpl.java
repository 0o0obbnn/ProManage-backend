package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IWebhookService;
import com.promanage.service.dto.request.CreateWebhookRequest;
import com.promanage.service.dto.request.UpdateWebhookRequest;
import com.promanage.service.entity.Webhook;
import com.promanage.service.mapper.WebhookMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/**
 * 开放平台 Webhook 服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WebhookServiceImpl implements IWebhookService {

    private final WebhookMapper webhookMapper;

    @Override
    @Transactional(readOnly = true)
    public List<Webhook> listByOrganization(final Long organizationId) {
        return webhookMapper.selectList(new LambdaQueryWrapper<Webhook>()
                .eq(Webhook::getOrganizationId, organizationId)
                .orderByDesc(Webhook::getCreateTime));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Webhook create(final Long organizationId, final Long operatorId, final CreateWebhookRequest request) {
        final Webhook webhook = new Webhook();
        webhook.setOrganizationId(organizationId);
        webhook.setName(request.getName());
        webhook.setUrl(request.getUrl());
        webhook.setSecret(request.getSecret());
        webhook.setEvents(request.getEvents() == null ? "*" : request.getEvents());
        webhook.setStatus(Webhook.STATUS_ENABLED);
        webhook.setCreatorId(operatorId);
        webhook.setUpdaterId(operatorId);
        webhookMapper.insert(webhook);
        log.info("创建 Webhook, id={}, organizationId={}, operatorId={}", webhook.getId(), organizationId, operatorId);
        return webhook;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Webhook update(final Long organizationId, final Long webhookId, final Long operatorId,
                          final UpdateWebhookRequest request) {
        final Webhook webhook = requireOwnedWebhook(organizationId, webhookId);
        if (request.getName() != null) {
            webhook.setName(request.getName());
        }
        if (request.getUrl() != null) {
            webhook.setUrl(request.getUrl());
        }
        if (request.getSecret() != null) {
            webhook.setSecret(request.getSecret());
        }
        if (request.getEvents() != null) {
            webhook.setEvents(request.getEvents());
        }
        if (request.getStatus() != null) {
            webhook.setStatus("ENABLED".equals(request.getStatus())
                    ? Webhook.STATUS_ENABLED : Webhook.STATUS_DISABLED);
        }
        webhook.setUpdaterId(operatorId);
        webhookMapper.updateById(webhook);
        log.info("更新 Webhook, id={}, organizationId={}, operatorId={}", webhookId, organizationId, operatorId);
        return webhook;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(final Long organizationId, final Long webhookId, final Long operatorId) {
        final Webhook webhook = requireOwnedWebhook(organizationId, webhookId);
        webhook.setUpdaterId(operatorId);
        webhookMapper.deleteById(webhook.getId());
        log.info("删除 Webhook, id={}, organizationId={}, operatorId={}", webhookId, organizationId, operatorId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Webhook> listEnabledForEvent(final Long organizationId, final String eventType) {
        final List<Webhook> webhooks = webhookMapper.selectList(new LambdaQueryWrapper<Webhook>()
                .eq(Webhook::getOrganizationId, organizationId)
                .eq(Webhook::getStatus, Webhook.STATUS_ENABLED));
        return webhooks.stream()
                .filter(w -> subscribes(w.getEvents(), eventType))
                .toList();
    }

    private Webhook requireOwnedWebhook(final Long organizationId, final Long webhookId) {
        final Webhook webhook = webhookMapper.selectById(webhookId);
        if (webhook == null || Boolean.TRUE.equals(webhook.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "Webhook 不存在");
        }
        if (!webhook.getOrganizationId().equals(organizationId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作其他组织的 Webhook");
        }
        return webhook;
    }

    static boolean subscribes(final String events, final String eventType) {
        if (events == null || events.isBlank() || "*".equals(events.trim())) {
            return true;
        }
        return Arrays.stream(events.split(","))
                .map(String::trim)
                .anyMatch(e -> e.equals(eventType));
    }

    /** 投递结果回写（供投递器使用） */
    @Transactional(rollbackFor = Exception.class)
    public void recordDelivery(final Long webhookId, final boolean ok) {
        final Webhook webhook = webhookMapper.selectById(webhookId);
        if (webhook != null) {
            webhook.setLastDeliveryAt(LocalDateTime.now());
            webhook.setLastDeliveryOk(ok);
            webhookMapper.updateById(webhook);
        }
    }
}
