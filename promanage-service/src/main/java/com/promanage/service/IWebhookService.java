package com.promanage.service;

import com.promanage.service.dto.request.CreateWebhookRequest;
import com.promanage.service.dto.request.UpdateWebhookRequest;
import com.promanage.service.entity.Webhook;

import java.util.List;

/**
 * 开放平台 Webhook 服务
 */
public interface IWebhookService {

    /** 按组织列出全部 Webhook */
    List<Webhook> listByOrganization(Long organizationId);

    /** 创建 Webhook，返回入库后的实体 */
    Webhook create(Long organizationId, Long operatorId, CreateWebhookRequest request);

    /** 更新 Webhook（可变字段全可选），返回更新后的实体 */
    Webhook update(Long organizationId, Long webhookId, Long operatorId, UpdateWebhookRequest request);

    /** 删除 Webhook（逻辑删除） */
    void delete(Long organizationId, Long webhookId, Long operatorId);

    /** 按订阅事件匹配出需投递的启用 Webhook */
    List<Webhook> listEnabledForEvent(Long organizationId, String eventType);
}
