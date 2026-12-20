package com.promanage.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.tenant.TenantContext;
import com.promanage.service.entity.SecurityPolicy;
import com.promanage.service.mapper.SecurityPolicyMapper;
import com.promanage.service.ISecurityPolicyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 安全策略服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SecurityPolicyServiceImpl extends ServiceImpl<SecurityPolicyMapper, SecurityPolicy> implements ISecurityPolicyService {

    @Override
    public List<SecurityPolicy> listPolicies() {
        log.info("查询当前组织的安全策略");
        return this.list(new LambdaQueryWrapper<SecurityPolicy>()
                .eq(SecurityPolicy::getDeleted, false));
    }

    @Override
    public List<SecurityPolicy> getActivePoliciesByScope(final String scope) {
        log.debug("查询 scope={} 下启用的安全策略", scope);
        return this.list(new LambdaQueryWrapper<SecurityPolicy>()
                .eq(SecurityPolicy::getScope, scope)
                .eq(SecurityPolicy::getEnabled, true)
                .eq(SecurityPolicy::getDeleted, false));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SecurityPolicy createPolicy(final SecurityPolicy policy) {
        log.info("创建安全策略: {}", policy.getName());
        final Long tenantId = TenantContext.getTenantId();
        policy.setOrganizationId(tenantId);
        policy.setEnabled(true);
        policy.setDeleted(false);
        this.save(policy);
        return policy;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SecurityPolicy updatePolicy(final SecurityPolicy request) {
        log.info("更新安全策略, id={}", request.getId());
        final SecurityPolicy policy = this.getById(request.getId());
        if (policy == null || Boolean.TRUE.equals(policy.getDeleted())) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "安全策略不存在");
        }

        if (request.getName() != null) {
            policy.setName(request.getName());
        }
        if (request.getScope() != null) {
            policy.setScope(request.getScope());
        }
        if (request.getRiskLevel() != null) {
            policy.setRiskLevel(request.getRiskLevel());
        }
        policy.setUpdateTime(LocalDateTime.now());
        this.updateById(policy);
        return policy;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateStatus(final Long id, final Boolean enabled) {
        log.info("更新安全策略状态, id={}, enabled={}", id, enabled);
        final SecurityPolicy policy = this.getById(id);
        if (policy == null || Boolean.TRUE.equals(policy.getDeleted())) {
            throw new BusinessException(ResultCode.DATA_NOT_FOUND, "安全策略不存在");
        }

        policy.setEnabled(enabled);
        policy.setUpdateTime(LocalDateTime.now());
        return this.updateById(policy);
    }
}
