package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.promanage.service.entity.AuditLog;
import com.promanage.service.mapper.AuditLogMapper;
import com.promanage.service.IAuditLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 审计日志服务实现
 */
@Service
@RequiredArgsConstructor
public class AuditLogServiceImpl implements IAuditLogService {

    private final AuditLogMapper auditLogMapper;

    @Override
    public void save(final AuditLog auditLog) {
        if (auditLog == null) {
            return;
        }
        auditLogMapper.insert(auditLog);
    }

    @Override
    public Page<AuditLog> queryAuditLogs(final Page<AuditLog> pageParam, final LambdaQueryWrapper<AuditLog> wrapper) {
        return auditLogMapper.selectPage(pageParam, wrapper);
    }

    @Override
    public AuditLog getAuditLogById(final Long id) {
        return auditLogMapper.selectById(id);
    }
}
