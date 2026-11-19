package com.promanage.infrastructure.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Security Headers Filter
 * <p>
 * Adds security-related HTTP response headers to every response.
 * These headers help protect against various security vulnerabilities including
 * XSS, clickjacking, MIME-sniffing, and other attacks.
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SecurityHeadersFilter extends OncePerRequestFilter {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    public static final String CSP_NONCE_ATTRIBUTE = "cspNonce";

    @Value("${promanage.security.headers.csp.enabled:true}")
    private boolean cspEnabled;

    @Value("${promanage.security.headers.hsts.enabled:true}")
    private boolean hstsEnabled;

    @Value("${promanage.security.headers.hsts.max-age:31536000}")
    private long hstsMaxAge;

    @Value("${promanage.security.headers.hsts.include-sub-domains:true}")
    private boolean hstsIncludeSubDomains;

    @Override
    protected void doFilterInternal(final HttpServletRequest request,
                                    final HttpServletResponse response,
                                    final FilterChain filterChain) throws ServletException, IOException {
        if (isWebSocketRequest(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        // Generate a unique nonce for this request
        final String nonce = generateNonce();
        request.setAttribute(CSP_NONCE_ATTRIBUTE, nonce);

        // Content-Security-Policy
        if (cspEnabled) {
            final String csp = "default-src 'self'; " +
                    "script-src 'self' 'nonce-" + nonce + "' https://cdn.jsdelivr.net; " +
                    "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
                    "img-src 'self' data: https:; " +
                    "font-src 'self' https://fonts.gstatic.com; " +
                    "connect-src 'self'; " +
                    "frame-src 'none'; " +
                    "object-src 'none'; " +
                    "base-uri 'self'; " +
                    "form-action 'self'; " +
                    "upgrade-insecure-requests";
            response.setHeader("Content-Security-Policy", csp);
        }

        // X-Frame-Options - Prevents clickjacking
        response.setHeader("X-Frame-Options", "DENY");

        // X-Content-Type-Options - Prevents MIME-sniffing
        response.setHeader("X-Content-Type-Options", "nosniff");

        // Strict-Transport-Security - Enforces HTTPS
        if (hstsEnabled && request.isSecure()) {
            final StringBuilder hsts = new StringBuilder(64).append("max-age=")
                    .append(hstsMaxAge);
            if (hstsIncludeSubDomains) {
                hsts.append("; includeSubDomains");
            }
            hsts.append("; preload");
            response.setHeader("Strict-Transport-Security", hsts.toString());
        }

        // Referrer-Policy - Controls referrer information
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");

        // Permissions-Policy - Controls browser features
        response.setHeader("Permissions-Policy",
                "camera=(), " +
                        "microphone=(), " +
                        "geolocation=(), " +
                        "payment=(), " +
                        "usb=(), " +
                        "magnetometer=(), " +
                        "gyroscope=(), " +
                        "accelerometer=()");

        // X-XSS-Protection - Enables browser XSS filter (legacy)
        response.setHeader("X-XSS-Protection", "1; mode=block");

        // Cross-Origin-Policies
        response.setHeader("Cross-Origin-Opener-Policy", "same-origin");
        response.setHeader("Cross-Origin-Resource-Policy", "same-origin");

        // Cache-Control for sensitive endpoints
        if (isSensitiveEndpoint(request.getRequestURI())) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, proxy-revalidate, max-age=0");
            response.setHeader("Pragma", "no-cache");
            response.setHeader("Expires", "0");
        }

        log.debug("Security headers added for request: {}", request.getRequestURI());

        filterChain.doFilter(request, response);
    }

    private boolean isWebSocketRequest(final HttpServletRequest request) {
        final String upgradeHeader = request.getHeader("Upgrade");
        return "websocket".equalsIgnoreCase(upgradeHeader);
    }

    private boolean isSensitiveEndpoint(final String uri) {
        return uri.contains("/auth/") ||
                uri.contains("/login") ||
                uri.contains("/register") ||
                uri.contains("/password") ||
                uri.contains("/admin/") ||
                uri.contains("/api/users/");
    }

    private String generateNonce() {
        final byte[] buffer = new byte[16];
        SECURE_RANDOM.nextBytes(buffer);
        return Base64.getEncoder().encodeToString(buffer);
    }

    @Override
    protected boolean shouldNotFilter(final HttpServletRequest request) {
        final String uri = request.getRequestURI();
        // Skip for static resources and public endpoints
        return uri.endsWith(".css") ||
                uri.endsWith(".js") ||
                uri.endsWith(".png") ||
                uri.endsWith(".jpg") ||
                uri.endsWith(".jpeg") ||
                uri.endsWith(".gif") ||
                uri.endsWith(".svg") ||
                uri.endsWith(".ico") ||
                uri.endsWith(".woff") ||
                uri.endsWith(".woff2") ||
                uri.endsWith(".ttf") ||
                uri.endsWith(".eot");
    }
}
