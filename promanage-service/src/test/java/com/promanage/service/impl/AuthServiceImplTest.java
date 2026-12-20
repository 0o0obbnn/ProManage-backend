package com.promanage.service.impl;

import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.BusinessException;
import com.promanage.common.entity.User;
import com.promanage.service.IEmailService;
import com.promanage.service.IUserService;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * AuthServiceImpl unit tests.
 * <p>
 * Focus on the forgot-password reset flow to verify it works
 * when the user is NOT logged in (no SecurityContext).
 * </p>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("AuthServiceImpl unit tests")
class AuthServiceImplTest {

    @Mock
    private IUserService userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private IEmailService emailService;

    @Mock
    private StringRedisTemplate redisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private TokenBlacklistService tokenBlacklistService;

    private AuthServiceImpl authService;

    private User testUser;

    @BeforeEach
    void setUp() throws Exception {
        // AuthServiceImpl has constructor injection for userService, passwordEncoder, emailService
        // and @Autowired(required=false) for redisTemplate (field injection)
        authService = new AuthServiceImpl(userService, passwordEncoder, emailService, jwtTokenProvider, tokenBlacklistService);

        // Inject redisTemplate mock via reflection since it's @Autowired(required=false) field injection
        Field redisTemplateField = AuthServiceImpl.class.getDeclaredField("redisTemplate");
        redisTemplateField.setAccessible(true);
        redisTemplateField.set(authService, redisTemplate);

        testUser = new User();
        testUser.setId(42L);
        testUser.setUsername("forgotuser");
        testUser.setEmail("forgot@example.com");
        testUser.setPassword("oldEncodedPassword");
        testUser.setDeleted(false);
        testUser.setStatus(0);
    }

    // ==================== Forgot-password reset: unauthenticated path ====================

    @Test
    @DisplayName("resetPassword should succeed when user is NOT logged in (verification code valid)")
    void shouldResetPasswordViaVerificationCode_whenUserNotLoggedIn() {
        // given - no SecurityContext is set, user is not logged in
        String email = "forgot@example.com";
        String code = "123456";
        String newPassword = "NewSecure@123";

        // Redis returns the stored code
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("password_reset:" + email)).thenReturn(code);

        // User lookup by email
        when(userService.getByEmail(email)).thenReturn(testUser);

        // when - should NOT throw even though no SecurityContext exists
        authService.resetPassword(email, code, newPassword);

        // then - Verify the verification-based method was called (NOT the admin method)
        verify(userService).resetPasswordByVerification(42L, newPassword);

        // Verify the code was deleted from Redis
        verify(redisTemplate).delete("password_reset:" + email);

        // Verify the admin-only resetPassword was NOT called
        verify(userService, never()).resetPassword(anyLong(), anyString());
    }

    @Test
    @DisplayName("resetPassword should throw when verification code is invalid")
    void shouldThrowWhenVerificationCodeInvalid_forPasswordReset() {
        // given
        String email = "forgot@example.com";
        String wrongCode = "000000";
        String storedCode = "123456";
        String newPassword = "NewSecure@123";

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("password_reset:" + email)).thenReturn(storedCode);

        // when & then
        assertThatThrownBy(() -> authService.resetPassword(email, wrongCode, newPassword))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("验证码无效或已过期");

        // Password should NOT have been updated
        verify(userService, never()).resetPasswordByVerification(anyLong(), anyString());
        verify(userService, never()).resetPassword(anyLong(), anyString());
    }

    @Test
    @DisplayName("resetPassword should throw when verification code expired")
    void shouldThrowWhenVerificationCodeExpired_forPasswordReset() {
        // given
        String email = "forgot@example.com";
        String code = "123456";
        String newPassword = "NewSecure@123";

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("password_reset:" + email)).thenReturn(null); // expired

        // when & then
        assertThatThrownBy(() -> authService.resetPassword(email, code, newPassword))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("验证码无效或已过期");

        verify(userService, never()).resetPasswordByVerification(anyLong(), anyString());
    }

    @Test
    @DisplayName("resetPassword should throw when user not found by email")
    void shouldThrowWhenUserNotFound_forPasswordReset() {
        // given
        String email = "nonexistent@example.com";
        String code = "123456";
        String newPassword = "NewSecure@123";

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("password_reset:" + email)).thenReturn(code);
        when(userService.getByEmail(email)).thenReturn(null);

        // when & then
        assertThatThrownBy(() -> authService.resetPassword(email, code, newPassword))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("用户不存在");

        verify(userService, never()).resetPasswordByVerification(anyLong(), anyString());
    }

    @Test
    @DisplayName("resetPassword should throw when user is deleted")
    void shouldThrowWhenUserDeleted_forPasswordReset() {
        // given
        String email = "deleted@example.com";
        String code = "123456";
        String newPassword = "NewSecure@123";

        User deletedUser = new User();
        deletedUser.setId(99L);
        deletedUser.setDeleted(true);

        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("password_reset:" + email)).thenReturn(code);
        when(userService.getByEmail(email)).thenReturn(deletedUser);

        // when & then
        assertThatThrownBy(() -> authService.resetPassword(email, code, newPassword))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("用户不存在");

        verify(userService, never()).resetPasswordByVerification(anyLong(), anyString());
    }

    // ==================== Redis unavailable fallback ====================

    @Test
    @DisplayName("resetPassword should fail gracefully when Redis is unavailable and code cannot be verified")
    void shouldFailWhenRedisUnavailable_forPasswordReset() throws Exception {
        // given - authService constructed without redisTemplate (it is @Autowired(required=false))
        AuthServiceImpl authServiceNoRedis = new AuthServiceImpl(userService, passwordEncoder, emailService, jwtTokenProvider, tokenBlacklistService);
        // redisTemplate is null inside, so isRedisAvailable() returns false

        String email = "forgot@example.com";
        String code = "123456";
        String newPassword = "NewSecure@123";

        // when & then - verifyResetCode returns false because redisTemplate is null
        assertThatThrownBy(() -> authServiceNoRedis.resetPassword(email, code, newPassword))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("验证码无效或已过期");
    }

    // ==================== B1: Account lockout (NIST SP 800-63B) ====================

    @Test
    @DisplayName("B1: after 5 consecutive failures the account is locked even with correct password")
    void shouldLockAccountAfterFiveFailures() {
        String email = "locktest@example.com";
        String wrongPassword = "WrongPwd123";
        String correctPassword = "CorrectPwd123";
        String failKey = "auth:login:fail:" + email;
        String lockKey = "auth:login:lock:" + email;

        // user exists, password does NOT match (simulating wrong password attempts)
        when(userService.getByEmail(email)).thenReturn(testUser);
        when(passwordEncoder.matches(wrongPassword, testUser.getPassword())).thenReturn(false);

        // stub Redis operations: increment fail counter, set TTL, and create lock key at 5th attempt
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        // first 4 attempts: count < 5, no lock set
        when(valueOperations.increment(failKey)).thenReturn(1L, 2L, 3L, 4L, 5L);

        // trigger 5 failed authentications
        for (int i = 0; i < 5; i++) {
            assertThatThrownBy(() -> authService.authenticate(email, wrongPassword))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("邮箱或密码错误");
        }

        // verify lock key was set on the 5th attempt
        verify(valueOperations).set(eq(lockKey), any(), eq(30L), eq(java.util.concurrent.TimeUnit.MINUTES));  // SP-4 S13: 锁值改为 UUID

        // 6th attempt: lock key now exists → blocked BEFORE password is checked.
        // hasKey returns true, so authenticate() throws immediately.
        when(redisTemplate.hasKey(lockKey)).thenReturn(true);

        assertThatThrownBy(() -> authService.authenticate(email, correctPassword))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("邮箱或密码错误");

        // password encoder should NOT be consulted when account is locked
        verify(passwordEncoder, never()).matches(correctPassword, testUser.getPassword());
    }

    @Test
    @DisplayName("B1: successful login resets the failure counter (delete called)")
    void shouldResetCounterOnSuccess() {
        String email = "resetsuccess@example.com";
        String password = "CorrectPwd123";

        // user exists (enabled, status=1) and password matches → success path
        User user = createTestUser();
        when(userService.getByEmail(email)).thenReturn(user);
        when(passwordEncoder.matches(password, user.getPassword())).thenReturn(true);

        // hasKey(lockKey) returns null by default (unstubbed Boolean) → not locked
        User result = authService.authenticate(email, password);

        assertThat(result).isNotNull();
        // failure counter must be cleared after success
        verify(redisTemplate).delete("auth:login:fail:" + email);
    }

    @Test
    @DisplayName("B1: authentication proceeds normally when Redis is unavailable (graceful degradation)")
    void shouldDegradeWhenRedisUnavailable() throws Exception {
        // authService WITHOUT redisTemplate injected → isRedisAvailable() returns false
        AuthServiceImpl authServiceNoRedis = new AuthServiceImpl(userService, passwordEncoder, emailService, jwtTokenProvider, tokenBlacklistService);

        String email = "noredis@example.com";
        String password = "CorrectPwd123";

        User user = createTestUser();
        when(userService.getByEmail(email)).thenReturn(user);
        when(passwordEncoder.matches(password, user.getPassword())).thenReturn(true);

        // should NOT throw and should NOT touch Redis at all
        User result = authServiceNoRedis.authenticate(email, password);

        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isEqualTo("testuser");
        verifyNoInteractions(redisTemplate);
    }

    // ==================== User status semantics (Bug 1 + Bug 2) ====================

    /**
     * Helper to create a User suitable for authenticate() tests.
     * Defaults: id=1, username="testuser", password="encoded", deleted=false, status=1 (enabled).
     */
    private User createTestUser() {
        User user = new User();
        user.setId(1L);
        user.setUsername("testuser");
        user.setPassword("encoded");
        user.setDeleted(false);
        user.setStatus(1);
        return user;
    }

    @Test
    @DisplayName("should reject login when user status is disabled (0)")
    void shouldRejectLogin_whenStatusIsDisabled() {
        User disabledUser = createTestUser();
        disabledUser.setStatus(0);
        when(userService.getByEmail("testuser@example.com")).thenReturn(disabledUser);
        when(passwordEncoder.matches("password", "encoded")).thenReturn(true);

        assertThatThrownBy(() -> authService.authenticate("testuser@example.com", "password"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("禁用");
    }

    @Test
    @DisplayName("should allow login when user status is enabled (1)")
    void shouldAllowLogin_whenStatusIsEnabled() {
        User enabledUser = createTestUser();
        enabledUser.setStatus(1);
        when(userService.getByEmail("testuser@example.com")).thenReturn(enabledUser);
        when(passwordEncoder.matches("password", "encoded")).thenReturn(true);

        User result = authService.authenticate("testuser@example.com", "password");
        assertThat(result).isNotNull();
        assertThat(result.getUsername()).isEqualTo("testuser");
    }

    @Test
    @DisplayName("should reject login when user status is locked (2)")
    void shouldRejectLogin_whenStatusIsLocked() {
        User lockedUser = createTestUser();
        lockedUser.setStatus(2);
        when(userService.getByEmail("testuser@example.com")).thenReturn(lockedUser);
        when(passwordEncoder.matches("password", "encoded")).thenReturn(true);

        assertThatThrownBy(() -> authService.authenticate("testuser@example.com", "password"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("锁定");
    }
}
