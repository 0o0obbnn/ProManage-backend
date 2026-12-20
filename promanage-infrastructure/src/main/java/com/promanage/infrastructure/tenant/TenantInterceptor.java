package com.promanage.infrastructure.tenant;

import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Tenant Interceptor
 * <p>
 * Extracts the tenant (organization) ID from the JWT token and stores it
 * in {@link TenantContext} for the duration of the request.
 * This enables automatic tenant isolation at the data access layer.
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TenantInterceptor implements HandlerInterceptor {

    private final JwtTokenProvider jwtTokenProvider;
    private final TokenBlacklistService tokenBlacklistService;

    private static final String AUTHORIZATION_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    @Override
    public boolean preHandle(@NonNull final HttpServletRequest request,
                            @NonNull HttpServletResponse response,
                            @NonNull Object handler) {
        // Extract token from Authorization header
        final String token = extractToken(request);

        if (token != null) {
            try {
                // S3: Skip tenant seeding for blacklisted (logged-out) tokens.
                // TokenBlacklistService.isBlacklisted fails-safe (returns false) if Redis is down,
                // so this does not break the request on infrastructure issues.
                if (tokenBlacklistService.isBlacklisted(token)) {
                    log.debug("Blacklisted token - skipping tenant context for uri: {}", request.getRequestURI());
                    return true;
                }

                // Extract organization ID from JWT token
                final Long organizationId = jwtTokenProvider.getOrganizationIdFromToken(token);

                if (organizationId != null) {
                    TenantContext.setTenantId(organizationId);
                    log.debug("Tenant context set - organizationId: {}, uri: {}",
                            organizationId, request.getRequestURI());
                } else {
                    log.debug("No organization ID in token for uri: {}", request.getRequestURI());
                }
            } catch (Exception e) {
                log.warn("Failed to extract tenant ID from token: {}", e.getMessage());
                // Don't fail the request - let authentication filter handle invalid tokens
            }
        }

        return true;
    }

    @Override
    public void afterCompletion(@NonNull HttpServletRequest request,
                                @NonNull HttpServletResponse response,
                                @NonNull Object handler,
                                Exception ex) {
        // Always clear the tenant context to prevent memory leaks
        TenantContext.clear();
        log.debug("Tenant context cleared");
    }

    /**
     * Extract JWT token from Authorization header
     *
     * @param request HttpServletRequest
     * @return JWT token string without Bearer prefix, or null if not present
     */
    private String extractToken(final HttpServletRequest request) {
        final String bearerToken = request.getHeader(AUTHORIZATION_HEADER);

        if (bearerToken != null && bearerToken.startsWith(BEARER_PREFIX)) {
            return bearerToken.substring(BEARER_PREFIX.length());
        }

        return null;
    }
}
