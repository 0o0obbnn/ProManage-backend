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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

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

    private static final String RATE_LIMIT_PREFIX = "rate_limit:";
    private static final String LOGIN_PREFIX = "login:";
    private static final String REGISTRATION_PREFIX = "register:";
    private static final String PASSWORD_RESET_PREFIX = "pwd_reset:";
    private static final String FORGOT_PASSWORD_PREFIX = "forgot_pwd:";

    private static final String IP_HEADER = "X-Forwarded-For";
    private static final String IP_HEADER_ALT = "X-Real-IP";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!enabled) {
            filterChain.doFilter(request, response);
            return;
        }

        String requestURI = request.getRequestURI();
        String clientIP = getClientIP(request);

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
    private void checkRateLimit(String clientIP, String prefix, int limit, Duration window) {
        String key = RATE_LIMIT_PREFIX + prefix + clientIP;

        Long currentCount = redisTemplate.opsForValue().increment(key);

        if (currentCount == null) {
            currentCount = 1L;
        }

        // Set expiration on first request
        if (currentCount == 1) {
            redisTemplate.expire(key, window.toMillis(), TimeUnit.MILLISECONDS);
        }

        log.debug("Rate limit check - key: {}, count: {}, limit: {}", key, currentCount, limit);

        if (currentCount > limit) {
            Long ttlSeconds = redisTemplate.getExpire(key);
            long retryAfterSeconds = ttlSeconds != null && ttlSeconds > 0 ? ttlSeconds : window.toSeconds();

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
    private void handleRateLimitExceeded(HttpServletResponse response, RateLimitExceededException e) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType("application/json");
        response.setHeader("Retry-After", String.valueOf(e.getRetryAfterSeconds()));

        String responseBody = "{\"code\":429,\"message\":\"" + e.getMessage() + "\",\"retryAfter\":" + e.getRetryAfterSeconds() + "}";
        response.getWriter().write(responseBody);

        log.warn("Rate limit response sent - message: {}, retryAfter: {}s", e.getMessage(), e.getRetryAfterSeconds());
    }

    /**
     * Extract client IP address from request
     *
     * @param request HttpServletRequest
     * @return Client IP address
     */
    private String getClientIP(HttpServletRequest request) {
        String ip = request.getHeader(IP_HEADER);
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader(IP_HEADER_ALT);
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // Handle multiple IPs in X-Forwarded-For (take first one)
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    private boolean isLoginEndpoint(String uri) {
        return uri.contains("/auth/login") || uri.contains("/auth/signin");
    }

    private boolean isRegistrationEndpoint(String uri) {
        return uri.contains("/auth/register") || uri.contains("/auth/signup");
    }

    private boolean isPasswordResetEndpoint(String uri) {
        return uri.contains("/auth/reset-password") || uri.contains("/auth/reset/password");
    }

    private boolean isForgotPasswordEndpoint(String uri) {
        return uri.contains("/auth/forgot-password") || uri.contains("/auth/forgot/password");
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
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
