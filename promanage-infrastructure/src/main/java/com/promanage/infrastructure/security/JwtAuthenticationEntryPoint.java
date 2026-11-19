package com.promanage.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * JWT Authentication Entry Point
 * <p>
 * Handles authentication failures by sending a RFC 9457 Problem Details
 * ({@code application/problem+json}) response. 对齐 ADR 0004。
 * 在未认证用户尝试访问受保护资源时触发。
 * </p>
 *
 * @author ProManage Team
 * @since 2025-09-30
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    /**
     * Handle authentication error
     *
     * @param request HTTP request
     * @param response HTTP response
     * @param authException Authentication exception
     * @throws IOException if I/O error occurs
     */
    @Override
    public void commence(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final AuthenticationException authException) throws IOException {

        log.warn("Unauthenticated request rejected: message={}, ip={}",
                authException.getMessage(),
                getClientIpAddress(request));

        // S6: 对齐 RFC 9457 —— 用 ProblemDetailFactory 生成标准 ProblemDetail，
        // Content-Type 为 application/problem+json（不再使用旧式 timestamp/status/error/message Map）
        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.UNAUTHORIZED,
                "Authentication failed: " + authException.getMessage());

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(problem));
        response.getWriter().flush();
    }

    /**
     * Get client IP address from request
     *
     * @param request HTTP request
     * @return Client IP address
     */
    private String getClientIpAddress(final HttpServletRequest request) {
        final String[] headers = {
                "X-Forwarded-For",
                "X-Real-IP",
                "Proxy-Client-IP",
                "WL-Proxy-Client-IP"
        };

        for (final String header : headers) {
            final String ip = request.getHeader(header);
            if (ip != null && !ip.isEmpty() && !"unknown".equalsIgnoreCase(ip)) {
                return ip.split(",")[0].trim();
            }
        }

        return request.getRemoteAddr();
    }
}
