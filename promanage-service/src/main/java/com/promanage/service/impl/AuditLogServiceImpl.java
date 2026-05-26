package com.promanage.service.impl;

import com.promanage.service.entity.AuditLog;
import com.promanage.service.mapper.AuditLogMapper;
import com.promanage.service.service.IAuditLogService;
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
    public void save(AuditLog auditLog) {
        if (auditLog == null) {
            return;
        }
        auditLogMapper.insert(auditLog);
    }
}
