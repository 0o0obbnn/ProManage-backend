package com.promanage.service.service;

import java.util.Map;

public interface IAnalyticsService {
    Map<String, Object> getDashboardStats(Long projectId);
    Map<String, Object> getDocumentStats(Long projectId);
    Map<String, Object> getTaskStats(Long projectId);
    Map<String, Object> getTestCaseReusability(Long projectId);
}
