package com.promanage.service;

import java.util.Map;

public interface IAnalyticsService {
    Map<String, Object> getDashboardStats(Long projectId);

    Map<String, Object> getDocumentStats(Long projectId);

    Map<String, Object> getTaskStats(Long projectId);

    Map<String, Object> getTestCaseReusability(Long projectId);

    /**
     * 多租户数据隔离版统计接口。当 projectId 为空时，仅统计指定组织（orgId）下可见项目的数据，
     * 避免跨组织聚合数据泄露。
     *
     * @param projectId 项目 ID（可为空）
     * @param orgId     组织 ID（用于在 projectId 为空时限定范围）
     * @return 仪表盘统计
     */
    Map<String, Object> getDashboardStats(Long projectId, Long orgId);

    Map<String, Object> getDocumentStats(Long projectId, Long orgId);

    Map<String, Object> getTaskStats(Long projectId, Long orgId);

    Map<String, Object> getTestCaseReusability(Long projectId, Long orgId);
}
