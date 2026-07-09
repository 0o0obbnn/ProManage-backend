package com.promanage.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.promanage.service.entity.SecurityPolicy;
import java.util.List;

/**
 * 安全策略服务接口
 */
public interface ISecurityPolicyService extends IService<SecurityPolicy> {
    
    /**
     * 获取当前组织的所有安全策略
     */
    List<SecurityPolicy> listPolicies();

    /**
     * 按 scope 查询启用的安全策略（供 PolicyEnforcementPoint 强制执行点使用）。
     *
     * @param scope 策略作用域（对应 @PolicyEnforced.scope()）
     * @return 该 scope 下已启用且未删除的策略列表
     */
    List<SecurityPolicy> getActivePoliciesByScope(String scope);

    /**
     * 创建安全策略
     */
    SecurityPolicy createPolicy(SecurityPolicy policy);

    /**
     * 更新安全策略
     */
    SecurityPolicy updatePolicy(SecurityPolicy policy);

    /**
     * 更新安全策略状态
     */
    boolean updateStatus(Long id, Boolean enabled);
}
