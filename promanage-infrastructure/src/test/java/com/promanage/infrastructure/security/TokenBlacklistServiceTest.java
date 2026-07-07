package com.promanage.infrastructure.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.ValueOperations;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Date;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("TokenBlacklistService 多端挤退测试 (B2)")
class TokenBlacklistServiceTest {

    @Mock
    private RedisTemplate<String, String> redisTemplate;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private ValueOperations<String, String> valueOps;

    @Mock
    private SetOperations<String, String> setOps;

    @InjectMocks
    private TokenBlacklistService tokenBlacklistService;

    private static final Long USER_ID = 1L;
    private static final String NEW_TOKEN = "new-jwt-token";
    private static final String OLD_TOKEN = "old-jwt-token";
    private static final String SESSION_KEY = "session:active:" + USER_ID;

    /** Mirror of TokenBlacklistService.generateTokenHash for test expectations. */
    private String hashOf(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @BeforeEach
    void setUp() {
        lenient().when(redisTemplate.opsForValue()).thenReturn(valueOps);
        lenient().when(redisTemplate.opsForSet()).thenReturn(setOps);
    }

    @Test
    @DisplayName("新登录时旧 token 被加入黑名单")
    void shouldBlacklistPreviousToken_whenNewLogin() {
        // session:active:{userId} 持有旧 token
        when(valueOps.getAndSet(SESSION_KEY, NEW_TOKEN)).thenReturn(OLD_TOKEN);

        // blacklistToken(OLD_TOKEN) 需要的 jwt 数据
        when(jwtTokenProvider.getUsernameFromToken(OLD_TOKEN)).thenReturn("tester");
        when(jwtTokenProvider.getUserIdFromToken(OLD_TOKEN)).thenReturn(USER_ID);
        long oldExp = System.currentTimeMillis() + 60_000L;
        when(jwtTokenProvider.getExpirationDateFromToken(OLD_TOKEN)).thenReturn(new Date(oldExp));

        // invalidatePreviousSession 设置新 token 为活跃需要的过期时间
        long newExp = System.currentTimeMillis() + 120_000L;
        when(jwtTokenProvider.getExpirationDateFromToken(NEW_TOKEN)).thenReturn(new Date(newExp));

        tokenBlacklistService.invalidatePreviousSession(USER_ID, NEW_TOKEN);

        // 旧 token 被加入黑名单: blacklist:token:{hash(old)} 被设置
        verify(valueOps).set(eq("blacklist:token:" + hashOf(OLD_TOKEN)), eq("1"), anyLong(), eq(TimeUnit.MILLISECONDS));
        // 新 token 被设置为活跃
        verify(valueOps).getAndSet(SESSION_KEY, NEW_TOKEN);
        verify(redisTemplate).expire(eq(SESSION_KEY), anyLong(), eq(TimeUnit.MILLISECONDS));
    }

    @Test
    @DisplayName("调用后新 token 被设为活跃会话")
    void shouldSetNewTokenAsActive() {
        when(valueOps.getAndSet(SESSION_KEY, NEW_TOKEN)).thenReturn(null);

        long newExp = System.currentTimeMillis() + 120_000L;
        when(jwtTokenProvider.getExpirationDateFromToken(NEW_TOKEN)).thenReturn(new Date(newExp));

        tokenBlacklistService.invalidatePreviousSession(USER_ID, NEW_TOKEN);

        verify(valueOps).getAndSet(SESSION_KEY, NEW_TOKEN);
        verify(redisTemplate).expire(eq(SESSION_KEY), anyLong(), eq(TimeUnit.MILLISECONDS));
    }

    @Test
    @DisplayName("无旧 session 时只设新 token，不加入黑名单")
    void shouldNotBlacklistWhenNoPreviousSession() {
        when(valueOps.getAndSet(SESSION_KEY, NEW_TOKEN)).thenReturn(null);

        long newExp = System.currentTimeMillis() + 120_000L;
        when(jwtTokenProvider.getExpirationDateFromToken(NEW_TOKEN)).thenReturn(new Date(newExp));

        tokenBlacklistService.invalidatePreviousSession(USER_ID, NEW_TOKEN);

        // 不应有任何黑名单写入
        verify(setOps, never()).add(anyString(), anyString());
        verify(valueOps, never()).set(startsWith("blacklist:token:"), anyString(), anyLong(), any());
        // 新 token 仍被设为活跃
        verify(valueOps).getAndSet(SESSION_KEY, NEW_TOKEN);
        verify(redisTemplate).expire(eq(SESSION_KEY), anyLong(), eq(TimeUnit.MILLISECONDS));
    }

    @Test
    @DisplayName("同一 token 重复登录不加入黑名单")
    void shouldNotBlacklistSameToken() {
        when(valueOps.getAndSet(SESSION_KEY, NEW_TOKEN)).thenReturn(NEW_TOKEN); // previousToken == newToken

        long newExp = System.currentTimeMillis() + 120_000L;
        when(jwtTokenProvider.getExpirationDateFromToken(NEW_TOKEN)).thenReturn(new Date(newExp));

        tokenBlacklistService.invalidatePreviousSession(USER_ID, NEW_TOKEN);

        // 同一 token 不应被黑名单
        verify(setOps, never()).add(anyString(), anyString());
        verify(valueOps, never()).set(startsWith("blacklist:token:"), anyString(), anyLong(), any());
        // 仍刷新活跃会话
        verify(valueOps).getAndSet(SESSION_KEY, NEW_TOKEN);
        verify(redisTemplate).expire(eq(SESSION_KEY), anyLong(), eq(TimeUnit.MILLISECONDS));
    }
}
