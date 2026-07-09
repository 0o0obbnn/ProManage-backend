package com.promanage.service.aspect;

import com.promanage.common.annotation.PolicyEnforced;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.service.ISecurityPolicyService;
import com.promanage.service.entity.SecurityPolicy;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * PolicyEnforcementPoint 单元测试（TD-04）
 * <p>
 * 验证安全策略强制执行的核心逻辑：
 * - HIGH/CRITICAL 策略拒绝非 SUPER_ADMIN 用户
 * - SUPER_ADMIN 绕过
 * - LOW/MEDIUM 策略允许
 * - 无策略时允许
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TD-04 PolicyEnforcementPoint 安全策略强制")
class PolicyEnforcementPointTest {

    @Mock
    private ISecurityPolicyService securityPolicyService;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private MethodSignature methodSignature;

    @InjectMocks
    private PolicyEnforcementPoint enforcementPoint;

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    /** 设置认证主体（指定角色） */
    private void setAuth(String... roles) {
        var authorities = java.util.Arrays.stream(roles)
                .map(r -> new SimpleGrantedAuthority("ROLE_" + r))
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("testuser", null, authorities));
    }

    private PolicyEnforced mockAnnotation(String scope) {
        PolicyEnforced annotation = mock(PolicyEnforced.class);
        when(annotation.scope()).thenReturn(scope);
        return annotation;
    }

    private SecurityPolicy makePolicy(String name, String riskLevel) {
        SecurityPolicy p = new SecurityPolicy();
        p.setName(name);
        p.setRiskLevel(riskLevel);
        p.setEnabled(true);
        p.setScope("TEST_SCOPE");
        return p;
    }

    // ---- HIGH/CRITICAL 策略拒绝 ----

    @Test
    @DisplayName("HIGH 策略拒绝普通用户")
    void highRiskPolicyDeniesNormalUser() throws Throwable {
        setAuth("USER");
        when(securityPolicyService.getActivePoliciesByScope("TEST_SCOPE"))
                .thenReturn(List.of(makePolicy("restrict-delete", "HIGH")));

        BusinessException ex = assertThrows(BusinessException.class, () ->
                enforcementPoint.enforcePolicy(joinPoint, mockAnnotation("TEST_SCOPE")));
        assertEquals(ResultCode.FORBIDDEN.getCode(), ex.getCode());
        verify(joinPoint, never()).proceed();
    }

    @Test
    @DisplayName("CRITICAL 策略拒绝普通用户")
    void criticalRiskPolicyDeniesNormalUser() throws Throwable {
        setAuth("PROJECT_ADMIN");
        when(securityPolicyService.getActivePoliciesByScope("TEST_SCOPE"))
                .thenReturn(List.of(makePolicy("lockdown", "CRITICAL")));

        assertThrows(BusinessException.class, () ->
                enforcementPoint.enforcePolicy(joinPoint, mockAnnotation("TEST_SCOPE")));
        verify(joinPoint, never()).proceed();
    }

    // ---- SUPER_ADMIN 绕过 ----

    @Test
    @DisplayName("SUPER_ADMIN 绕过 HIGH 策略")
    void superAdminBypassesHighPolicy() throws Throwable {
        setAuth("SUPER_ADMIN");
        when(joinPoint.proceed()).thenReturn("ok");

        Object result = enforcementPoint.enforcePolicy(joinPoint, mockAnnotation("TEST_SCOPE"));

        assertEquals("ok", result);
        verify(securityPolicyService, never()).getActivePoliciesByScope(anyString());
        verify(joinPoint).proceed();
    }

    // ---- LOW/MEDIUM 策略允许 ----

    @Test
    @DisplayName("LOW 策略允许普通用户")
    void lowRiskPolicyAllowsNormalUser() throws Throwable {
        setAuth("USER");
        when(securityPolicyService.getActivePoliciesByScope("TEST_SCOPE"))
                .thenReturn(List.of(makePolicy("log-only", "LOW")));
        when(joinPoint.proceed()).thenReturn("ok");

        Object result = enforcementPoint.enforcePolicy(joinPoint, mockAnnotation("TEST_SCOPE"));

        assertEquals("ok", result);
        verify(joinPoint).proceed();
    }

    @Test
    @DisplayName("MEDIUM 策略允许普通用户")
    void mediumRiskPolicyAllowsNormalUser() throws Throwable {
        setAuth("USER");
        when(securityPolicyService.getActivePoliciesByScope("TEST_SCOPE"))
                .thenReturn(List.of(makePolicy("warn", "MEDIUM")));
        when(joinPoint.proceed()).thenReturn("ok");

        Object result = enforcementPoint.enforcePolicy(joinPoint, mockAnnotation("TEST_SCOPE"));

        assertEquals("ok", result);
        verify(joinPoint).proceed();
    }

    // ---- 无策略允许 ----

    @Test
    @DisplayName("无匹配策略允许操作")
    void noPolicyAllowsOperation() throws Throwable {
        setAuth("USER");
        when(securityPolicyService.getActivePoliciesByScope("EMPTY_SCOPE"))
                .thenReturn(Collections.emptyList());
        when(joinPoint.proceed()).thenReturn("ok");

        Object result = enforcementPoint.enforcePolicy(joinPoint, mockAnnotation("EMPTY_SCOPE"));

        assertEquals("ok", result);
        verify(joinPoint).proceed();
    }

    // ---- 混合策略（一条 HIGH + 一条 LOW）----

    @Test
    @DisplayName("混合策略中有 HIGH 则拒绝（deny 优先）")
    void mixedPoliciesWithHighDenies() throws Throwable {
        setAuth("USER");
        when(securityPolicyService.getActivePoliciesByScope("TEST_SCOPE"))
                .thenReturn(List.of(
                        makePolicy("low-policy", "LOW"),
                        makePolicy("high-policy", "HIGH")
                ));

        assertThrows(BusinessException.class, () ->
                enforcementPoint.enforcePolicy(joinPoint, mockAnnotation("TEST_SCOPE")));
        verify(joinPoint, never()).proceed();
    }
}
