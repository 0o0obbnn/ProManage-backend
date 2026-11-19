package com.promanage.infrastructure.config;

import com.promanage.infrastructure.interceptor.ApiLoggingInterceptor;
import com.promanage.infrastructure.tenant.TenantInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置类
 * <p>
 * 配置拦截器：
 * - 租户拦截器：从JWT提取组织ID并设置到TenantContext
 * - API日志拦截器：记录API请求日志
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-09
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final ApiLoggingInterceptor apiLoggingInterceptor;
    private final TenantInterceptor tenantInterceptor;

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {
        // 租户拦截器 - 必须在所有API请求之前执行
        registry.addInterceptor(tenantInterceptor)
                .addPathPatterns("/api/**")
                .order(1)
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/register",
                        "/api/auth/forgot-password/**",
                        "/api/health",
                        "/api/actuator/**",
                        "/error"
                );

        // API日志拦截器
        registry.addInterceptor(apiLoggingInterceptor)
                .addPathPatterns("/api/**")
                .order(2)
                .excludePathPatterns(
                        "/api/health",
                        "/api/actuator/**"
                );
    }
}
