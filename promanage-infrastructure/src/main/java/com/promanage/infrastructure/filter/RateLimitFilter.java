package com.promanage.infrastructure.filter;

import com.promanage.common.exception.RateLimitExceededException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Collections;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

/**
 * Rate Limit Filter
 * <p>
 * Implements rate limiting for authentication endpoints using Redis-backed token bucket algorithm.
 * Prevents brute force attacks on login, registration, and password reset endpoints.
 * </p>
 * <p>
 * Rate Limits (per IP address):
 * <ul>
 *   <li>Login: 5 attempts per minute</li>
 *   <li>Registration: 3 attempts per hour</li>
 *   <li>Password Reset: 3 attempts per hour</li>
 *   <li>Forgot Password: 3 attempts per hour</li>
 * </ul>
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
@Slf4j

@Component
@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    /**
     * 原子 INCR + PEXPIRE Lua 脚本（修复非原子 INCR/EXPIRE：若两步之间 JVM/Redis 崩溃，
     * key 无 TTL → 永久限流锁死）。脚本在首次 INCR（count==1）时设置 PEXPIRE，单次 Redis 往返完成。
     */
    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT;
    static {
        RATE_LIMIT_SCRIPT = new DefaultRedisScript<>();
        RATE_LIMIT_SCRIPT.setScriptText(
                "local count = redis.call('incr', KEYS[1]) " +
                "if count == 1 then redis.call('pexpire', KEYS[1], ARGV[1]) end " +
                "return count");
        RATE_LIMIT_SCRIPT.setResultType(Long.class);
    }


    private final RedisTemplate<String, String> redisTemplate;

    @Value("${promanage.security.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${promanage.security.rate-limit.login.limit:5}")
    private int loginLimit;

    @Value("${promanage.security.rate-limit.login.window-minutes:1}")
    private int loginWindowMinutes;

    @Value("${promanage.security.rate-limit.registration.limit:3}")
    private int registrationLimit;

    @Value("${promanage.security.rate-limit.registration.window-hours:1}")
    private int registrationWindowHours;

    @Value("${promanage.security.rate-limit.password-reset.limit:3}")
    private int passwordResetLimit;

    @Value("${promanage.security.rate-limit.password-reset.window-hours:1}")
    private int passwordResetWindowHours;

    /**
     * 是否信任 X-Forwarded-For / X-Real-IP 头（安全修复 H9）。
     * 默认 false：仅当部署在会"重写"这些头的可信代理之后才置 true，否则限流可被伪造头绕过。
     */
    @Value("${promanage.security.rate-limit.trust-forwarded-headers:false}")
    private boolean trustForwardedHeaders;

    private static final String RATE_LIMIT_PREFIX = "rate_limit:";
    private static final String LOGIN_PREFIX = "login:";
    private static final String REGISTRATION_PREFIX = "register:";
    private static final String PASSWORD_RESET_PREFIX = "pwd_reset:";
    private static final String FORGOT_PASSWORD_PREFIX = "forgot_pwd:";

    private static final String IP_HEADER = "X-Forwarded-For";
    private static final String IP_HEADER_ALT = "X-Real-IP";

    @Override
    protected void doFilterInternal(final HttpServletRequest request,
                                    final HttpServletResponse response,
                                    final FilterChain filterChain) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        final String requestURI = request.getRequestURI();
        final String clientIP = getClientIP(request);

        try {
            // Check rate limit based on endpoint
            if (isLoginEndpoint(requestURI)) {
                checkRateLimit(clientIP, LOGIN_PREFIX, loginLimit, Duration.ofMinutes(loginWindowMinutes));
            } else if (isRegistrationEndpoint(requestURI)) {
                checkRateLimit(clientIP, REGISTRATION_PREFIX, registrationLimit, Duration.ofHours(registrationWindowHours));
            } else if (isPasswordResetEndpoint(requestURI)) {
                checkRateLimit(clientIP, PASSWORD_RESET_PREFIX, passwordResetLimit, Duration.ofHours(passwordResetWindowHours));
            } else if (isForgotPasswordEndpoint(requestURI)) {
                checkRateLimit(clientIP, FORGOT_PASSWORD_PREFIX, passwordResetLimit, Duration.ofHours(passwordResetWindowHours));
            }

            filterChain.doFilter(request, response);

        } catch (RateLimitExceededException e) {
            handleRateLimitExceeded(response, e);
        }
    }

    /**
     * Check if the request has exceeded the rate limit
     *
     * @param clientIP  Client IP address
     * @param prefix    Rate limit key prefix
     * @param limit     Maximum attempts allowed
     * @param window    Time window for the limit
     * @throws RateLimitExceededException if limit exceeded
     */
    private void checkRateLimit(final String clientIP, final String prefix, final int limit, final Duration window) {
        final String key = RATE_LIMIT_PREFIX + prefix + clientIP;

        // 原子 INCR + 条件 PEXPIRE：单次 Redis 往返，避免崩溃后 key 无 TTL 永久锁死
        Long currentCount = redisTemplate.execute(
                RATE_LIMIT_SCRIPT,
                Collections.singletonList(key),
                String.valueOf(window.toMillis()));

        if (currentCount == null) {
            currentCount = 1L;
        }

        log.debug("Rate limit check - key: {}, count: {}, limit: {}", key, currentCount, limit);

        if (currentCount > limit) {
            final Long ttlSeconds = redisTemplate.getExpire(key);
            final long retryAfterSeconds = ttlSeconds != null && ttlSeconds > 0 ? ttlSeconds : window.toSeconds();

            log.warn("Rate limit exceeded - key: {}, count: {}, limit: {}, retryAfter: {}s",
                    key, currentCount, limit, retryAfterSeconds);

            throw new RateLimitExceededException(
                    "Too many attempts. Please try again later.",
                    retryAfterSeconds
            );
        }
    }

    /**
     * Handle rate limit exceeded response
     *
     * @param response HttpServletResponse
     * @param e        RateLimitExceededException
     * @throws IOException if response writing fails
     */
    private void handleRateLimitExceeded(final HttpServletResponse response, final RateLimitExceededException e) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType("application/json");
        response.setHeader("Retry-After", String.valueOf(e.getRetryAfterSeconds()));

        final String responseBody = "{\"code\":429,\"message\":\"" + e.getMessage() + "\",\"retryAfter\":" + e.getRetryAfterSeconds() + "}";
        response.getWriter().write(responseBody);

        log.warn("Rate limit response sent - message: {}, retryAfter: {}s", e.getMessage(), e.getRetryAfterSeconds());
    }

    /**
     * Extract client IP address from request
     *
     * @param request HttpServletRequest
     * @return Client IP address
     */
    private String getClientIP(final HttpServletRequest request) {
        // 安全修复(H9)：默认不信任可伪造的 X-Forwarded-For / X-Real-IP —— 否则攻击者每次轮换该头
        // 即可获得全新限流桶，绕过登录/注册/改密的暴力破解防护。
        // 仅当部署在会"重写"(而非透传)这些头的可信代理之后，才显式开启 trust-forwarded-headers。
        if (trustForwardedHeaders) {
            String ip = request.getHeader(IP_HEADER);
            if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getHeader(IP_HEADER_ALT);
            }
            if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                // X-Forwarded-For 可能是 "client, proxy1, proxy2"，取第一个
                if (ip.contains(",")) {
                    ip = ip.split(",")[0].trim();
                }
                return ip;
            }
        }
        return request.getRemoteAddr();
    }

    private boolean isLoginEndpoint(final String uri) {
        final String path = StringUtils.trimTrailingCharacter(uri, '/');
        return PATH_MATCHER.match("/**/auth/login", path) || PATH_MATCHER.match("/**/auth/signin", path);
    }

    private boolean isRegistrationEndpoint(final String uri) {
        final String path = StringUtils.trimTrailingCharacter(uri, '/');
        return PATH_MATCHER.match("/**/auth/register", path) || PATH_MATCHER.match("/**/auth/signup", path);
    }

    private boolean isPasswordResetEndpoint(final String uri) {
        final String path = StringUtils.trimTrailingCharacter(uri, '/');
        // H1: 修复路径失配 —— SecurityConfig 白名单中的真实端点为 /api/v1/auth/reset-password
        return PATH_MATCHER.match("/api/v1/auth/reset-password", path);
    }

    private boolean isForgotPasswordEndpoint(final String uri) {
        final String path = StringUtils.trimTrailingCharacter(uri, '/');
        // H1: 修复路径失配 —— 真实端点为 /api/v1/auth/forgot-password/send-code 与
        // /api/v1/auth/forgot-password/reset，旧模式 /**/auth/forgot-password 均无法命中
        return PATH_MATCHER.match("/api/v1/auth/forgot-password/*", path);
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        final String uri = request.getRequestURI();
        // Skip rate limiting for static resources and documentation
        return uri.startsWith("/swagger-ui") ||
                uri.startsWith("/v3/api-docs") ||
                uri.startsWith("/webjars") ||
                uri.startsWith("/actuator/health") ||
                uri.startsWith("/favicon.ico") ||
                uri.endsWith(".css") ||
                uri.endsWith(".js") ||
                uri.endsWith(".html") ||
                uri.endsWith(".ico") ||
                uri.endsWith(".png") ||
                uri.endsWith(".jpg") ||
                uri.endsWith(".svg");
    }
}
