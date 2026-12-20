package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.entity.Organization;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.IBillingService;
import com.promanage.service.ILicenseService;
import com.promanage.service.IPermissionService;
import com.promanage.service.dto.request.LicenseActivateRequest;
import com.promanage.service.dto.request.SubscribeRequest;
import com.promanage.service.dto.response.BillingPlanResponse;
import com.promanage.service.dto.response.OrganizationSubscriptionResponse;
import com.promanage.service.entity.Document;
import com.promanage.service.entity.License;
import com.promanage.service.entity.Project;
import com.promanage.service.entity.Task;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.mapper.LicenseMapper;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.ProjectMapper;
import com.promanage.service.mapper.TaskMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 计费订阅服务实现（M4 最小可用，无支付网关）。
 * 配额生效依据 = tb_license.plan_type（LicenseQuotaAspect 按 FREE/TRIAL/其他 三档判定），
 * 因此开通/变更订阅必须同时写 License 与 tb_organization.subscription_plan，二者缺一即出现
 * 「改了套餐但配额不生效」的断层。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BillingServiceImpl implements IBillingService {

    private static final String PLAN_FREE = "FREE";
    private static final String PLAN_BASIC = "BASIC";
    private static final String PLAN_PROFESSIONAL = "PROFESSIONAL";
    private static final String PLAN_ENTERPRISE = "ENTERPRISE";
    private static final List<String> VALID_PLANS =
            List.of(PLAN_FREE, PLAN_BASIC, PLAN_PROFESSIONAL, PLAN_ENTERPRISE);
    private static final int DEFAULT_MONTHS = 12;

    private final OrganizationMapper organizationMapper;
    private final LicenseMapper licenseMapper;
    private final ProjectMapper projectMapper;
    private final DocumentMapper documentMapper;
    private final TaskMapper taskMapper;
    private final ILicenseService licenseService;
    private final IPermissionService permissionService;

    @Override
    public List<BillingPlanResponse> listPlans() {
        return List.of(
                plan(PLAN_FREE, "免费版", 0, 5, 5, 50, 100, 1,
                        List.of("5 个席位", "5 个项目", "50 篇文档", "100 个任务", "1GB 存储")),
                plan(PLAN_BASIC, "基础版", 49, 15, 20, 500, 1000, 10,
                        List.of("15 个席位", "20 个项目", "500 篇文档", "1000 个任务", "10GB 存储")),
                plan(PLAN_PROFESSIONAL, "专业版", 149, 50, 100, 5000, 10000, 100,
                        List.of("50 个席位", "100 个项目", "5000 篇文档", "10000 个任务", "100GB 存储")),
                plan(PLAN_ENTERPRISE, "企业版", BillingPlanResponse.CONTACT_SALES,
                        BillingPlanResponse.UNLIMITED, BillingPlanResponse.UNLIMITED,
                        BillingPlanResponse.UNLIMITED, BillingPlanResponse.UNLIMITED, 1024,
                        List.of("席位/项目/文档/任务不限", "1TB 存储", "专属支持"))
        );
    }

    private BillingPlanResponse plan(final String code, final String name, final int price,
                                     final int seats, final int projects, final int documents,
                                     final int tasks, final int storageGb, final List<String> features) {
        return BillingPlanResponse.builder()
                .code(code)
                .name(name)
                .priceCnyPerMonth(price)
                .maxSeats(seats)
                .maxProjects(projects)
                .maxDocuments(documents)
                .maxTasks(tasks)
                .storageGb(storageGb)
                .features(features)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public OrganizationSubscriptionResponse getSubscription(final Long organizationId, final Long operatorId) {
        final Organization org = requireOrganization(organizationId);
        final License license = latestLicense(organizationId);
        final Long usedProjects = projectMapper.selectCount(new LambdaQueryWrapper<Project>()
                .eq(Project::getOrganizationId, organizationId)
                .eq(Project::getDeleted, false));
        final List<Long> projectIds = projectMapper.selectList(new LambdaQueryWrapper<Project>()
                        .eq(Project::getOrganizationId, organizationId)
                        .eq(Project::getDeleted, false))
                .stream().map(Project::getId).toList();
        Long usedDocuments = 0L;
        Long usedTasks = 0L;
        if (!projectIds.isEmpty()) {
            usedDocuments = documentMapper.selectCount(new LambdaQueryWrapper<Document>()
                    .in(Document::getProjectId, projectIds)
                    .eq(Document::getDeleted, false));
            usedTasks = taskMapper.selectCount(new LambdaQueryWrapper<Task>()
                    .in(Task::getProjectId, projectIds)
                    .eq(Task::getDeleted, false));
        }

        return OrganizationSubscriptionResponse.builder()
                .organizationId(organizationId)
                .plan(org.getSubscriptionPlan())
                .expiresAt(org.getSubscriptionExpiresAt() == null ? null : org.getSubscriptionExpiresAt().toString())
                .licensePlanType(license != null ? license.getPlanType() : null)
                .licenseStatus(license != null ? license.getStatus() : null)
                .licenseSeatsQuota(license != null ? license.getSeatsQuota() : null)
                .licenseValidUntil(license != null && license.getValidUntil() != null
                        ? license.getValidUntil().toString() : null)
                .usedProjects(usedProjects)
                .usedDocuments(usedDocuments)
                .usedTasks(usedTasks)
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrganizationSubscriptionResponse subscribe(final Long organizationId, final SubscribeRequest request,
                                                      final Long operatorId) {
        final String plan = request.getPlan() == null ? "" : request.getPlan().trim().toUpperCase(Locale.ROOT);
        if (!VALID_PLANS.contains(plan)) {
            throw new BusinessException(ResultCode.PARAM_ERROR, "无效套餐: " + plan + "，可选 " + VALID_PLANS);
        }
        if (!permissionService.isOrganizationAdmin(operatorId, organizationId)) {
            throw new BusinessException(ResultCode.FORBIDDEN, "您不是该组织管理员，无权变更订阅");
        }
        requireOrganization(organizationId);

        final int months = request.getMonths() == null ? DEFAULT_MONTHS : request.getMonths();
        License license = latestLicense(organizationId);
        if (license == null) {
            license = licenseService.ensureTrialLicense(organizationId, operatorId);
        }

        if (PLAN_FREE.equals(plan)) {
            // 降级：License 置回 FREE（配额回到免费档），订阅到期清空
            license.setPlanType(PLAN_FREE);
            license.setStatus("ACTIVE");
            license.setUpdaterId(operatorId);
            licenseMapper.updateById(license);
            organizationMapper.updateById(organizationWithPlan(organizationId, PLAN_FREE, null, operatorId));
            log.info("组织订阅降级为 FREE, organizationId={}, operatorId={}", organizationId, operatorId);
        } else {
            // 开通/升级：activateLicense 统一写 planType/seatsQuota/validUntil 并置 ACTIVE
            final LicenseActivateRequest activate = new LicenseActivateRequest();
            activate.setPlanType(plan);
            activate.setSeatsQuota(seatsFor(plan));
            activate.setValidUntil(LocalDateTime.now().plusMonths(months));
            licenseService.activateLicense(organizationId, activate, operatorId);
            organizationMapper.updateById(organizationWithPlan(organizationId, plan,
                    LocalDateTime.now().plusMonths(months), operatorId));
            log.info("组织订阅开通/变更成功, organizationId={}, plan={}, months={}, operatorId={}",
                    organizationId, plan, months, operatorId);
        }

        return getSubscription(organizationId, operatorId);
    }

    private Organization organizationWithPlan(final Long organizationId, final String plan,
                                              final LocalDateTime expiresAt, final Long operatorId) {
        final Organization org = new Organization();
        org.setId(organizationId);
        org.setSubscriptionPlan(plan);
        org.setSubscriptionExpiresAt(expiresAt);
        org.setUpdatedAt(LocalDateTime.now());
        org.setUpdatedBy(operatorId);
        return org;
    }

    private int seatsFor(final String plan) {
        return switch (plan) {
            case PLAN_BASIC -> 15;
            case PLAN_PROFESSIONAL -> 50;
            case PLAN_ENTERPRISE -> BillingPlanResponse.UNLIMITED;
            default -> 5;
        };
    }

    private Organization requireOrganization(final Long organizationId) {
        final Organization org = organizationMapper.selectById(organizationId);
        if (org == null || Boolean.TRUE.equals(org.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "组织不存在");
        }
        return org;
    }

    private License latestLicense(final Long organizationId) {
        return licenseMapper.selectList(new LambdaQueryWrapper<License>()
                        .eq(License::getOrganizationId, organizationId))
                .stream()
                .max(Comparator.comparing(License::getCreateTime,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
    }
}
