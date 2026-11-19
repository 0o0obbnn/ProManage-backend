package com.promanage.infrastructure.security;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * Token Blacklist Service
 * <p>
 * Manages JWT token blacklist for secure logout functionality.
 * Stores blacklisted tokens in Redis with automatic expiration.
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-03
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private final RedisTemplate<String, String> redisTemplate;
    private final JwtTokenProvider jwtTokenProvider;

    private static final String BLACKLIST_PREFIX = "blacklist:token:";
    private static final String BLACKLIST_SET_PREFIX = "blacklist:user:";
    private static final String ACTIVE_SESSION_PREFIX = "session:active:";

    /**
     * Blacklist a JWT token
     *
     * @param token JWT token to blacklist
     */
    @SuppressWarnings("PMD.AvoidThrowingRawExceptionTypes") // PMD: 原始 RuntimeException 是有意透传给全局处理器的 500 兜底（换 BusinessException 会改变响应语义），附 cause 保留堆栈
    public void blacklistToken(final String token) {
        if (token == null || token.isBlank()) {
            log.warn("Attempt to blacklist empty token");
            return;
        }

        try {
            // Extract token ID (jti claim) or use token hash if jti not available
            final String tokenId = extractTokenId(token);
            final String username = jwtTokenProvider.getUsernameFromToken(token);
            final Long userId = jwtTokenProvider.getUserIdFromToken(token);

            // Calculate remaining time until token expiration
            final long expirationTime = jwtTokenProvider.getExpirationDateFromToken(token).getTime();
            final long currentTime = System.currentTimeMillis();
            final long ttl = Math.max(expirationTime - currentTime, 0);

            if (ttl > 0) {
                // Store in blacklist with TTL matching token expiration
                final String blacklistKey = BLACKLIST_PREFIX + tokenId;
                redisTemplate.opsForValue().set(blacklistKey, "1", ttl, TimeUnit.MILLISECONDS);

                // Also track by user for audit purposes
                final String userBlacklistKey = BLACKLIST_SET_PREFIX + userId;
                redisTemplate.opsForSet().add(userBlacklistKey, tokenId);
                redisTemplate.expire(userBlacklistKey, ttl, TimeUnit.MILLISECONDS);

                log.info("Token blacklisted successfully - user: {}, tokenId: {}, ttl: {}ms",
                        username, tokenId, ttl);
            } else {
                log.warn("Attempt to blacklist already expired token - user: {}", username);
            }

        } catch (Exception e) {
            log.error("Failed to blacklist token", e);
            throw new RuntimeException("Token blacklisting failed", e);
        }
    }

    /**
     * B2: 多端挤退 — 将用户当前活跃的旧 token 加入黑名单，设置新 token 为活跃。
     * <p>
     * 用 session:active:{userId} 追踪用户当前唯一活跃 token。
     * 新登录时：读取旧 token → 黑名单 → 设置新 token 为活跃。
     * JwtAuthenticationFilter 已检查 isBlacklisted() → 旧 token 请求被拒。
     *
     * @param userId   用户ID
     * @param newToken 新登录生成的 JWT
     */
    public void invalidatePreviousSession(final Long userId, final String newToken) {
        if (userId == null || newToken == null || newToken.isBlank()) {
            return;
        }
        try {
            final String sessionKey = ACTIVE_SESSION_PREFIX + userId;

            // C1 修复: 原子 getAndSet —— 拿到旧值的同时写入新值，消除并发竞态
            final String previousToken = redisTemplate.opsForValue().getAndSet(sessionKey, newToken);

            // 设置新 token 的 TTL（getAndSet 不带 TTL）
            final long expirationTime = jwtTokenProvider.getExpirationDateFromToken(newToken).getTime();
            final long ttl = Math.max(expirationTime - System.currentTimeMillis(), 0);
            if (ttl > 0) {
                redisTemplate.expire(sessionKey, ttl, TimeUnit.MILLISECONDS);
            }

            // H3 修复: 先写新 token（已完成），再尽力黑名单旧 token
            // 即使 blacklistToken 失败，新 token 已登记为活跃，不影响追踪
            if (previousToken != null && !previousToken.equals(newToken)) {
                try {
                    blacklistToken(previousToken);
                    log.info("多端挤退: 用户 {} 旧会话已失效", userId);
                } catch (Exception e) {
                    log.warn("旧 token 黑名单失败（不影响新登录）, userId={}", userId, e);
                }
            }
        } catch (Exception e) {
            log.error("多端挤退处理失败, userId={}", userId, e);
        }
    }

    /**
     * #7 修复: 改密/重置密码后吊销用户当前活跃会话。
     * <p>
     * 读取 session:active:{userId} 中登记的 token 加入黑名单并移除登记，
     * 使该用户已签发的 JWT 立即失效（旧 token 不再存活至自然过期）。
     * 尽力而为：Redis 异常时仅记录日志，不阻断改密主流程。
     *
     * @param userId 用户ID
     */
    public void invalidateActiveSession(final Long userId) {
        if (userId == null) {
            return;
        }
        try {
            final String sessionKey = ACTIVE_SESSION_PREFIX + userId;
            final String activeToken = redisTemplate.opsForValue().get(sessionKey);
            if (activeToken != null && !activeToken.isBlank()) {
                blacklistToken(activeToken);
            }
            redisTemplate.delete(sessionKey);
            log.info("用户 {} 活跃会话已吊销（密码已变更）", userId);
        } catch (Exception e) {
            log.error("吊销活跃会话失败, userId={}", userId, e);
        }
    }

    /**
     * Check if a token is blacklisted
     *
     * @param token JWT token to check
     * @return true if token is blacklisted
     */
    public boolean isBlacklisted(final String token) {
        if (token == null || token.isBlank()) {
            return false;
        }

        try {
            final String tokenId = extractTokenId(token);
            final String blacklistKey = BLACKLIST_PREFIX + tokenId;

            final Boolean isBlacklisted = redisTemplate.hasKey(blacklistKey);
            final boolean result = Boolean.TRUE.equals(isBlacklisted);

            if (result) {
                log.debug("Token is blacklisted: {}", tokenId);
            }

            return result;

        } catch (Exception e) {
            log.error("Error checking token blacklist status", e);
            // Fail safe - if we can't determine, assume not blacklisted
            return false;
        }
    }

    /**
     * Get all blacklisted tokens for a specific user
     *
     * @param userId User ID
     * @return Number of blacklisted tokens for the user
     */
    public long getUserBlacklistCount(final Long userId) {
        if (userId == null) {
            return 0;
        }

        try {
            final String userBlacklistKey = BLACKLIST_SET_PREFIX + userId;
            final Long count = redisTemplate.opsForSet().size(userBlacklistKey);
            return count != null ? count : 0;

        } catch (Exception e) {
            log.error("Error getting user blacklist count for user: {}", userId, e);
            return 0;
        }
    }

    /**
     * Clear all blacklisted tokens for a specific user
     *
     * @param userId User ID
     */
    public void clearUserBlacklist(final Long userId) {
        if (userId == null) {
            return;
        }

        try {
            final String userBlacklistKey = BLACKLIST_SET_PREFIX + userId;
            final java.util.Set<String> tokenIds = redisTemplate.opsForSet().members(userBlacklistKey);

            if (tokenIds != null) {
                // Remove individual token blacklist entries
                for (final String tokenId : tokenIds) {
                    final String blacklistKey = BLACKLIST_PREFIX + tokenId;
                    redisTemplate.delete(blacklistKey);
                }
            }

            // Remove user blacklist set
            redisTemplate.delete(userBlacklistKey);
            log.info("Cleared blacklist for user: {}", userId);

        } catch (Exception e) {
            log.error("Error clearing user blacklist for user: {}", userId, e);
        }
    }

    /**
     * Extract token identifier using token hash
     * <p>
     * Since we don't have a jti (JWT ID) claim, we use the SHA-256 hash
     * of the token as a unique identifier for blacklisting.
     * </p>
     *
     * @param token JWT token
     * @return Token identifier (SHA-256 hash)
     */
    private String extractTokenId(final String token) {
        return generateTokenHash(token);
    }

    /**
     * Generate a hash of the token for identification
     * <p>
     * Uses SHA-256 for cryptographically secure hashing with low collision probability.
     * The hash is encoded as hexadecimal for storage in Redis.
     * </p>
     *
     * @param token JWT token
     * @return Token hash (64-character hexadecimal string)
     */
    @SuppressWarnings("PMD.AvoidThrowingRawExceptionTypes") // PMD: 原始 RuntimeException 是有意透传给全局处理器的 500 兜底（换 BusinessException 会改变响应语义），附 cause 保留堆栈
    private String generateTokenHash(final String token) {
        try {
            final java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            final byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(hash);
        } catch (java.security.NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm not available", e);
            throw new RuntimeException("Failed to generate token hash", e);
        }
    }

    /**
     * Clean up expired blacklist entries (can be scheduled)
     */
    public void cleanupExpiredTokens() {
        log.debug("Starting token blacklist cleanup");

        // Redis will handle TTL expiration automatically
        // This method can be used for additional cleanup if needed

        // For now, just log statistics
        try {
            final java.util.Set<String> keys = scanKeys(BLACKLIST_PREFIX + "*");
            log.info("Token blacklist cleanup completed. Active blacklisted tokens: {}", keys.size());
        } catch (Exception e) {
            log.error("Error during token blacklist cleanup", e);
        }
    }

    /**
     * Get blacklist statistics
     *
     * @return Blacklist statistics
     */
    public BlacklistStatistics getStatistics() {
        try {
            final java.util.Set<String> tokenKeys = scanKeys(BLACKLIST_PREFIX + "*");
            final java.util.Set<String> userKeys = scanKeys(BLACKLIST_SET_PREFIX + "*");

            final long totalBlacklisted = tokenKeys.size();
            final long totalUsers = userKeys.size();

            return new BlacklistStatistics(totalBlacklisted, totalUsers);

        } catch (Exception e) {
            log.error("Error getting blacklist statistics", e);
            return new BlacklistStatistics(0, 0);
        }
    }

    /**
     * H4 修复: 用 SCAN 替代 KEYS，避免阻塞 Redis。
     * #8 修复: 连接纳入 try-with-resources —— 原实现只关闭 cursor，池化模式下每次调用泄漏一个连接。
     */
    private java.util.Set<String> scanKeys(final String pattern) {
        final java.util.Set<String> keys = new java.util.HashSet<>();
        try (org.springframework.data.redis.connection.RedisConnection connection = redisTemplate.getConnectionFactory().getConnection();
             org.springframework.data.redis.core.Cursor<byte[]> cursor = connection.scan(
                     org.springframework.data.redis.core.ScanOptions.scanOptions()
                             .match(pattern).count(500).build())) {
            while (cursor.hasNext()) {
                keys.add(new String(cursor.next()));
            }
        } catch (Exception e) {
            log.warn("SCAN 失败, pattern={}: {}", pattern, e.getMessage());
        }
        return keys;
    }

    public static class BlacklistStatistics {
        private final long totalBlacklistedTokens;
        private final long totalUsersWithBlacklistedTokens;

        public BlacklistStatistics(final long totalBlacklistedTokens, final long totalUsersWithBlacklistedTokens) {
            this.totalBlacklistedTokens = totalBlacklistedTokens;
            this.totalUsersWithBlacklistedTokens = totalUsersWithBlacklistedTokens;
        }

        public long getTotalBlacklistedTokens() {
            return totalBlacklistedTokens;
        }

        public long getTotalUsersWithBlacklistedTokens() {
            return totalUsersWithBlacklistedTokens;
        }
    }
}