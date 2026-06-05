package com.promanage.service;

import java.util.Map;

/**
 * 多角色工作台聚合服务
 */
public interface IDashboardService {

    Map<String, Object> getDevTaskFlow(Long userId);

    Map<String, Object> getPmFeedbackAggregate(Long userId);

    Map<String, Object> getExecPortfolio(Long userId);

    Map<String, Object> getQaLab(Long userId);

    Map<String, Object> getAuditorTimeline(Long userId);
}
