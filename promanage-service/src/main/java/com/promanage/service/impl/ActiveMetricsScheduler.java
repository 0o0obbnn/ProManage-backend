package com.promanage.service.impl;

import com.promanage.service.mapper.UserEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;

import java.time.LocalDateTime;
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

    // 组织 ID -> (指标名称 -> 指标值) 的并发哈希表缓存
    private final Map<Long, Map<String, Integer>> metricsCache = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        calculateMetrics();
    }

    @Scheduled(fixedRate = 86400000) // 每 24 小时执行一次
    public void calculateMetrics() {
        log.info("开始计算周活跃度指标 (WAU/WAT)...");
        LocalDateTime since = LocalDateTime.now().minusDays(7);

        // 开发环境下默认组织 ID = 1L
        Long defaultOrgId = 1L;

        int activeUsers = userEventMapper.countActiveUsers(since, defaultOrgId);
        int activeTeams = userEventMapper.countActiveTeams(since, defaultOrgId);

        Map<String, Integer> orgMetrics = new ConcurrentHashMap<>();
        orgMetrics.put("weeklyActiveUsers", activeUsers);
        orgMetrics.put("weeklyActiveTeams", activeTeams);

        metricsCache.put(defaultOrgId, orgMetrics);
        log.info("周活跃度指标聚合完毕: orgId={}, WAU={}, WAT={}", defaultOrgId, activeUsers, activeTeams);
    }

    /**
     * 获取指定组织的活跃度指标
     */
    public Map<String, Integer> getMetricsForOrg(Long orgId) {
        if (orgId == null) {
            orgId = 1L;
        }
        return metricsCache.getOrDefault(orgId, Map.of(
                "weeklyActiveUsers", 0,
                "weeklyActiveTeams", 0
        ));
    }
}
