package com.promanage.service.impl;

import com.promanage.common.entity.User;
import com.promanage.common.exception.BusinessException;
import com.promanage.infrastructure.filter.RateLimitFilter;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.service.IEmailService;
import com.promanage.service.IUserService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * H1 回归测试：限流路径匹配 + 验证码防爆破计数（纯单元，无 Spring 上下文 / 无 DB）。
 * <p>
 * 覆盖两个修复点：
 * <ol>
 *   <li>RateLimitFilter 端点模式匹配 —— 旧模式（ant 通配前缀 + "auth/forgot-password"）
 *       无法命中真实端点 {@code /api/v1/auth/forgot-password/send-code} 与
 *       {@code /api/v1/auth/forgot-password/reset}（AuthController 实际路由），
 *       导致忘记/重置密码流程完全不限流；</li>
 *   <li>AuthServiceImpl 验证码计数逻辑 —— 同一邮箱校验失败累计 5 次作废验证码、
 *       新验证码重置计数、send-code 60 秒发送频率限制。</li>
 * </ol>
 * 放在 service 模块是因为它依赖 promanage-infrastructure（RateLimitFilter）与
 * promanage-service（AuthServiceImpl）两类，service 是能同时看到两者的最低层模块。
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("H1 回归：限流端点模式匹配与验证码防爆破计数")
class RateLimitPatternTest {

    private static final String EMAIL = "h1@example.com";
    private static final String CODE_KEY = "password_reset:" + EMAIL;
    private static final String FAIL_KEY = "password_reset_fail:" + EMAIL;
    private static final String SEND_KEY = "password_reset_send:" + EMAIL;
    private static final String CLIENT_IP = "127.0.0.1";

    // ==================== Part 1: RateLimitFilter 端点模式匹配 ====================

    @Mock
    private RedisTemplate<String, String> filterRedisTemplate;

    private RateLimitFilter rateLimitFilter() {
        RateLimitFilter filter = new RateLimitFilter(filterRedisTemplate);
        // @Value 注入的字段在纯单测中通过反射设置，等价于配置默认值
        ReflectionTestUtils.setField(filter, "enabled", true);
        ReflectionTestUtils.setField(filter, "passwordResetLimit", 3);
        ReflectionTestUtils.setField(filter, "passwordResetWindowHours", 1);
        return filter;
    }

    private void assertRateLimitBucket(String uri, String bucketPrefix) throws Exception {
        when(filterRedisTemplate.execute(any(DefaultRedisScript.class), anyList(), any()))
                .thenReturn(1L);

        RateLimitFilter filter = rateLimitFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        // 命中正确限流桶：key = rate_limit:<bucket>:<clientIP>
        verify(filterRedisTemplate).execute(any(DefaultRedisScript.class),
                eq(List.of("rate_limit:" + bucketPrefix + CLIENT_IP)), any());
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("send-code 真实端点应命中 forgot_pwd 限流桶（旧模式失配不设限）")
    void sendCodeEndpoint_shouldHitForgotPasswordBucket() throws Exception {
        assertRateLimitBucket("/api/v1/auth/forgot-password/send-code", "forgot_pwd:");
    }

    @Test
    @DisplayName("forgot-password/reset 真实端点应命中 forgot_pwd 限流桶（旧模式失配不设限）")
    void forgotPasswordResetEndpoint_shouldHitForgotPasswordBucket() throws Exception {
        assertRateLimitBucket("/api/v1/auth/forgot-password/reset", "forgot_pwd:");
    }

    @Test
    @DisplayName("/api/v1/auth/reset-password 应命中 pwd_reset 限流桶")
    void resetPasswordEndpoint_shouldHitPasswordResetBucket() throws Exception {
        assertRateLimitBucket("/api/v1/auth/reset-password", "pwd_reset:");
    }

    @Test
    @DisplayName("非认证端点不做限流（不触碰 Redis 计数）")
    void nonAuthEndpoint_shouldNotTouchRedis() throws Exception {
        RateLimitFilter filter = rateLimitFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/projects");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verifyNoInteractions(filterRedisTemplate);
        verify(chain).doFilter(request, response);
    }

    @Test
    @DisplayName("超出限流阈值返回 429 且不继续执行过滤链")
    void forgotPasswordEndpoint_overLimit_shouldReturn429() throws Exception {
        when(filterRedisTemplate.execute(any(DefaultRedisScript.class), anyList(), any()))
                .thenReturn(4L); // 超过 passwordResetLimit=3

        RateLimitFilter filter = rateLimitFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/forgot-password/send-code");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(429);
        assertThat(response.getHeader("Retry-After")).isNotBlank();
        verify(chain, never()).doFilter(request, response);
    }

    // ==================== Part 2: 验证码防爆破计数（AuthServiceImpl） ====================

    @Mock
    private IUserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private IEmailService emailService;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUpAuthService() throws Exception {
        authService = new AuthServiceImpl(userService, passwordEncoder, emailService,
                jwtTokenProvider, tokenBlacklistService);
        // redisTemplate 为 @Autowired(required=false) 字段注入，单测中通过反射注入 mock
        Field redisTemplateField = AuthServiceImpl.class.getDeclaredField("redisTemplate");
        redisTemplateField.setAccessible(true);
        redisTemplateField.set(authService, redisTemplate);
    }

    private User registeredUser() {
        User user = new User();
        user.setId(42L);
        user.setEmail(EMAIL);
        user.setDeleted(false);
        user.setStatus(1);
        return user;
    }

    @Test
    @DisplayName("第 1 次校验失败：计数器设置 5 分钟 TTL，验证码保留")
    void verifyResetCode_firstFailure_setsCounterTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CODE_KEY)).thenReturn("123456");
        when(valueOperations.increment(FAIL_KEY)).thenReturn(1L);

        assertThat(authService.verifyResetCode(EMAIL, "000000")).isFalse();

        verify(redisTemplate).expire(FAIL_KEY, 5L, TimeUnit.MINUTES);
        verify(redisTemplate, never()).delete(CODE_KEY);
    }

    @Test
    @DisplayName("第 4 次校验失败：仍未达阈值，验证码保留可继续尝试")
    void verifyResetCode_fourthFailure_keepsCode() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CODE_KEY)).thenReturn("123456");
        when(valueOperations.increment(FAIL_KEY)).thenReturn(4L);

        assertThat(authService.verifyResetCode(EMAIL, "000000")).isFalse();

        verify(redisTemplate, never()).delete(CODE_KEY);
    }

    @Test
    @DisplayName("第 5 次校验失败：达到阈值，验证码被作废（后续 get 返回 null）")
    void verifyResetCode_fifthFailure_invalidatesCode() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CODE_KEY)).thenReturn("123456");
        when(valueOperations.increment(FAIL_KEY)).thenReturn(5L);

        assertThat(authService.verifyResetCode(EMAIL, "000000")).isFalse();

        verify(redisTemplate).delete(CODE_KEY);
    }

    @Test
    @DisplayName("验证码正确：校验通过且不产生失败计数")
    void verifyResetCode_correctCode_returnsTrueWithoutCounting() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(CODE_KEY)).thenReturn("123456");

        assertThat(authService.verifyResetCode(EMAIL, "123456")).isTrue();

        verify(valueOperations, never()).increment(anyString());
    }

    @Test
    @DisplayName("send-code 60 秒内重复发送：拒绝且不发送邮件")
    void sendPasswordResetCode_withinInterval_throwsAndSkipsEmail() {
        when(userService.getByEmail(EMAIL)).thenReturn(registeredUser());
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(eq(SEND_KEY), eq("1"), eq(60L), eq(TimeUnit.SECONDS)))
                .thenReturn(false);

        assertThatThrownBy(() -> authService.sendPasswordResetCode(EMAIL))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("发送过于频繁");

        verify(emailService, never()).sendPasswordResetCode(anyString(), anyString());
    }

    @Test
    @DisplayName("send-code 首次发送：写入验证码并重置上一轮失败计数")
    void sendPasswordResetCode_firstSend_storesCodeAndResetsCounter() {
        when(userService.getByEmail(EMAIL)).thenReturn(registeredUser());
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent(eq(SEND_KEY), eq("1"), eq(60L), eq(TimeUnit.SECONDS)))
                .thenReturn(true);

        authService.sendPasswordResetCode(EMAIL);

        verify(valueOperations).set(eq(CODE_KEY), anyString(), eq(5L), eq(TimeUnit.MINUTES));
        verify(redisTemplate).delete(FAIL_KEY);
        verify(emailService).sendPasswordResetCode(eq(EMAIL), anyString());
    }
}
