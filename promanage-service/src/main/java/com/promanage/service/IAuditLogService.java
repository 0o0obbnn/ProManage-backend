package com.promanage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.service.entity.AuditLog;

/**
 * 审计日志服务
 */
public interface IAuditLogService {

    /**
     * 保存审计日志
     */
    void save(AuditLog auditLog);

    /**
     * 分页查询审计日志（透传 MyBatis-Plus 条件与分页参数）。
     *
     * @param pageParam 分页参数
     * @param wrapper   查询条件
     * @return 分页结果
     */
    Page<AuditLog> queryAuditLogs(Page<AuditLog> pageParam, LambdaQueryWrapper<AuditLog> wrapper);

    /**
     * 根据主键查询审计日志，不存在返回 null。
     *
     * @param id 审计日志ID
     * @return 审计日志实体，不存在时返回 null
     */
    AuditLog getAuditLogById(Long id);
}
