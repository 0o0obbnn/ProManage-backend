package com.promanage.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.common.domain.ResultCode;
import com.promanage.common.exception.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * ProblemDetail AccessDeniedHandler
 * <p>
 * 处理 Spring Security 过滤器链中抛出的 {@link AccessDeniedException}（例如普通用户访问
 * {@code .hasRole("SUPER_ADMIN")} 保护的接口）。原本未配置，会回退到 Spring Boot 默认错误页，
 * 破坏 RFC 9457 契约。S5：补充此处理器，输出标准 {@code application/problem+json}（对齐 ADR 0004）。
 * </p>
 *
 * <p>注意：{@code @RestControllerAdvice}（GlobalExceptionHandler）只能捕获进入
 * {@code DispatcherServlet} 之后的异常；Security 过滤器链中的异常必须由本 Handler 处理。</p>
 *
 * @author ProManage Team
 * @since 2026-07-08
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProblemDetailAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void handle(
            final HttpServletRequest request,
            final HttpServletResponse response,
            final AccessDeniedException accessDeniedException) throws IOException {

        log.warn("Access denied: message={}, uri={}, ip={}",
                accessDeniedException.getMessage(),
                request.getRequestURI(),
                getClientIpAddress(request));

        final ProblemDetail problem = ProblemDetailFactory.of(ResultCode.FORBIDDEN,
                accessDeniedException.getMessage());

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType("application/problem+json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(problem));
        response.getWriter().flush();
    }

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
