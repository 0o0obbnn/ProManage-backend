package com.promanage.service.service;

import com.promanage.service.entity.AuditLog;

/**
 * 审计日志服务
 */
public interface IAuditLogService {

    /**
     * 保存审计日志
     */
    void save(AuditLog auditLog);
}
