package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.promanage.common.entity.Organization;
import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.entity.UsageSnapshot;
import com.promanage.service.mapper.OrganizationMapper;
import com.promanage.service.mapper.UsageSnapshotMapper;
import com.promanage.service.mapper.UserEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 活跃用户/团队北极星指标定时聚合调度与缓存
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ActiveMetricsScheduler {

    private final UserEventMapper userEventMapper;
    private final OrganizationMapper organizationMapper;
    private final UsageSnapshotMapper usageSnapshotMapper;

    // PMD.ImmutableField 抑制：@Value 字段注入不能用于 final 字段
    @Value("${promanage.metrics.active.enabled:true}")
    @SuppressWarnings("PMD.ImmutableField")
    private boolean enabled = true;

    @Value("${promanage.metrics.active.startup-enabled:true}")
    @SuppressWarnings("PMD.ImmutableField")
    private boolean startupEnabled = true;

    // 组织 ID -> (指标名称 -> 指标值) 的并发哈希表缓存
    private final Map<Long, Map<String, Integer>> metricsCache = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        if (!enabled || !startupEnabled) {
            log.info("启动期周活跃度指标聚合已关闭");
            return;
        }
        calculateMetrics();
    }

    @Scheduled(fixedRate = 86_400_000) // 每 24 小时执行一次
    public void calculateMetrics() {
        if (!enabled) {
            log.debug("周活跃度指标聚合已关闭");
            return;
        }
        log.info("开始计算周活跃度指标 (WAU/WAT)...");
        final LocalDateTime since = LocalDateTime.now().minusDays(7);
        final LocalDate snapshotDate = LocalDate.now();

        final List<Organization> activeOrganizations = organizationMapper.findByActiveStatus(true);
        for (final Organization organization : activeOrganizations) {
            final Long orgId = organization.getId();
            if (orgId == null) {
                continue;
            }

            // #3 修复: @Scheduled 线程无 TenantContext，会让 TenantLineInnerInterceptor 把
            // tb_user_event / tb_usage_snapshot 的 SQL 改写成 organization_id = 0（WAU/WAT 恒 0、快照重复插入）。
            // 逐组织补齐租户上下文，finally 清理防止 ThreadLocal 泄漏到线程池。
            TenantContext.setTenantId(orgId);
            try {
                final int activeUsers = userEventMapper.countActiveUsers(since, orgId);
                final int activeTeams = userEventMapper.countActiveTeams(since, orgId);

                final Map<String, Integer> orgMetrics = new ConcurrentHashMap<>();
                orgMetrics.put("weeklyActiveUsers", activeUsers);
                orgMetrics.put("weeklyActiveTeams", activeTeams);

                metricsCache.put(orgId, orgMetrics);
                upsertUsageSnapshot(orgId, snapshotDate, activeUsers);
                log.info("周活跃度指标聚合完毕: orgId={}, WAU={}, WAT={}", orgId, activeUsers, activeTeams);
            } finally {
                TenantContext.clear();
            }
        }
    }

    /**
     * 获取指定组织的活跃度指标
     */
    public Map<String, Integer> getMetricsForOrg(final Long orgId) {
        final long effectiveOrgId = orgId != null ? orgId : 1L;
        return metricsCache.getOrDefault(effectiveOrgId, Map.of(
                "weeklyActiveUsers", 0,
                "weeklyActiveTeams", 0
        ));
    }

    private void upsertUsageSnapshot(final Long orgId, final LocalDate snapshotDate, final int activeUsers) {
        final UsageSnapshot existing = usageSnapshotMapper.selectOne(
                new LambdaQueryWrapper<UsageSnapshot>()
                        .eq(UsageSnapshot::getOrganizationId, orgId)
                        .eq(UsageSnapshot::getSnapshotDate, snapshotDate)
                        .eq(UsageSnapshot::getDeleted, false)
        );

        if (existing != null) {
            existing.setActiveSeats(activeUsers);
            existing.setUpdateTime(LocalDateTime.now());
            usageSnapshotMapper.updateById(existing);
            return;
        }

        final UsageSnapshot snapshot = new UsageSnapshot();
        snapshot.setOrganizationId(orgId);
        snapshot.setSnapshotDate(snapshotDate);
        snapshot.setActiveSeats(activeUsers);
        snapshot.setStorageBytes(0L);
        snapshot.setApiCalls(0L);
        snapshot.setDeleted(false);
        snapshot.setCreateTime(LocalDateTime.now());
        snapshot.setUpdateTime(LocalDateTime.now());
        usageSnapshotMapper.insert(snapshot);
    }
}
