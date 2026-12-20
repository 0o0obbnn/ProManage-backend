package com.promanage.service.aspect;

import java.util.Locale;
import com.promanage.common.annotation.PolicyEnforced;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.ISecurityPolicyService;
import com.promanage.service.entity.SecurityPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

/**
 * 安全策略强制执行点（TD-04 / ADR-0007）。
 * <p>
 * AOP 拦截器，拦截标注了 {@link PolicyEnforced} 的 Controller 方法。
 * 查询 {@code tb_security_policy} 中匹配 scope 且 enabled 的策略，
 * 对 riskLevel=CRITICAL 或 HIGH 的策略执行 deny 模式检查：
 * <ul>
 *   <li>SUPER_ADMIN 始终绕过（与数据层租户绕过一致）。</li>
 *   <li>非 SUPER_ADMIN 用户命中 HIGH/CRITICAL 策略时抛 FORBIDDEN。</li>
 *   <li>无匹配策略或 riskLevel=LOW/MEDIUM 时默认允许。</li>
 * </ul>
 * </p>
 * <p>
 * <b>最小可用强制层</b>：产品语义明确前，提供基础的 deny-by-risk-level 能力。
 * 策略配置通过 PolicyController 的 CRUD API 管理（tb_security_policy 表）。
 * </p>
 *
 * @author ProManage Team
 * @since 2.0.26
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class PolicyEnforcementPoint {

    /** 需要强制拒绝的风险等级（deny 模式） */
    private static final Set<String> DENY_RISK_LEVELS = Set.of("CRITICAL", "HIGH");

    private final ISecurityPolicyService securityPolicyService;

    /**
     * 拦截 @PolicyEnforced 标注的方法，执行安全策略检查。
     */
    @Around("@annotation(policyEnforced)")
    public Object enforcePolicy(final ProceedingJoinPoint joinPoint, final PolicyEnforced policyEnforced) throws Throwable {
        final String scope = policyEnforced.scope();

        // SUPER_ADMIN 绕过所有策略检查
        if (isSuperAdmin()) {
            log.debug("SUPER_ADMIN 绕过安全策略检查: scope={}", scope);
            return joinPoint.proceed();
        }

        // 查询该 scope 下启用的策略
        final List<SecurityPolicy> activePolicies = securityPolicyService.getActivePoliciesByScope(scope);

        // 检查是否有 HIGH/CRITICAL 策略需要拒绝
        final boolean shouldDeny = activePolicies.stream()
                .anyMatch(p -> p.getRiskLevel() != null
                        && DENY_RISK_LEVELS.contains(p.getRiskLevel().toUpperCase(Locale.ROOT)));

        if (shouldDeny) {
            log.warn("安全策略拒绝操作: scope={}, policies={}, user={}",
                    scope,
                    activePolicies.stream().map(SecurityPolicy::getName).toList(),
                    SecurityContextHolder.getContext().getAuthentication() != null
                            ? SecurityContextHolder.getContext().getAuthentication().getName() : "anonymous");
            throw new BusinessException(ResultCode.FORBIDDEN,
                    "该操作已被安全策略限制（riskLevel=HIGH/CRITICAL），请联系管理员");
        }

        return joinPoint.proceed();
    }

    /**
     * 检查当前认证主体是否为 SUPER_ADMIN。
     */
    private boolean isSuperAdmin() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_SUPER_ADMIN"::equals);
    }
}
