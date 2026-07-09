package com.promanage.infrastructure.tenant;

import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * TenantInterceptor 单元测试。
 * <p>
 * 验证 S3 安全修复：黑名单 token 不得注入 TenantContext。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TenantInterceptor 黑名单隔离测试 (S3)")
class TenantInterceptorTest {

    private static final String BEARER = "Bearer ";
    private static final Long ORG_ID = 42L;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @InjectMocks
    private TenantInterceptor tenantInterceptor;

    @BeforeEach
    void setUp() {
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("黑名单 token：不设置 TenantContext，请求继续")
    void blacklistedToken_doesNotSetTenantContext() throws Exception {
        String token = "blacklisted.jwt.token";
        when(request.getHeader("Authorization")).thenReturn(BEARER + token);
        when(tokenBlacklistService.isBlacklisted(token)).thenReturn(true);

        boolean result = tenantInterceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
        assertThat(TenantContext.getTenantId()).isNull();
        verify(jwtTokenProvider, never()).getOrganizationIdFromToken(token);
    }

    @Test
    @DisplayName("非黑名单 token：正常设置 TenantContext")
    void nonBlacklistedToken_setsTenantContext() throws Exception {
        String token = "valid.jwt.token";
        when(request.getHeader("Authorization")).thenReturn(BEARER + token);
        when(tokenBlacklistService.isBlacklisted(token)).thenReturn(false);
        when(jwtTokenProvider.getOrganizationIdFromToken(token)).thenReturn(ORG_ID);

        boolean result = tenantInterceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
        assertThat(TenantContext.getTenantId()).isEqualTo(ORG_ID);
    }

    @Test
    @DisplayName("无 Authorization 头：不设置 TenantContext，请求继续")
    void noToken_doesNotSetTenantContext() throws Exception {
        when(request.getHeader("Authorization")).thenReturn(null);

        boolean result = tenantInterceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
        assertThat(TenantContext.getTenantId()).isNull();
        verify(tokenBlacklistService, never()).isBlacklisted(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("Redis 异常（isBlacklisted 返回 false 容错）：不影响请求")
    void redisDown_doesNotBreakRequest() throws Exception {
        String token = "valid.jwt.token";
        when(request.getHeader("Authorization")).thenReturn(BEARER + token);
        // 模拟 Redis 异常被外层 try-catch 兜底
        when(tokenBlacklistService.isBlacklisted(token)).thenThrow(new RuntimeException("Redis down"));

        boolean result = tenantInterceptor.preHandle(request, response, new Object());

        // 仍不阻断请求
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("非 Bearer 前缀的 Authorization：跳过处理")
    void nonBearerHeader_skipped() throws Exception {
        lenient().when(request.getHeader("Authorization")).thenReturn("Basic abc123");

        boolean result = tenantInterceptor.preHandle(request, response, new Object());

        assertThat(result).isTrue();
        assertThat(TenantContext.getTenantId()).isNull();
    }
}
