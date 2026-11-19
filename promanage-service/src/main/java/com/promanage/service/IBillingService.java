package com.promanage.service;

import com.promanage.service.dto.request.SubscribeRequest;
import com.promanage.service.dto.response.BillingPlanResponse;
import com.promanage.service.dto.response.OrganizationSubscriptionResponse;

import java.util.List;

/**
 * 计费订阅服务（M4 计费最小可用：套餐目录 + 订阅状态 + 开通/变更）。
 * 无支付网关：开通即生效；配额依据 = tb_license.plan_type（经 LicenseQuotaAspect 生效）。
 */
public interface IBillingService {

    /** 套餐目录（代码内常量，与 LicenseQuotaAspect 配额映射对齐） */
    List<BillingPlanResponse> listPlans();

    /** 组织当前订阅状态（计划 + License + 配额用量） */
    OrganizationSubscriptionResponse getSubscription(Long organizationId, Long operatorId);

    /** 开通/变更订阅：统一写 License（配额生效）+ tb_organization.subscription_plan */
    OrganizationSubscriptionResponse subscribe(Long organizationId, SubscribeRequest request, Long operatorId);
}
