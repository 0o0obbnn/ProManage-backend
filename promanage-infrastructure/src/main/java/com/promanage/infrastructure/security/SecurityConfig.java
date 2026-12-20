package com.promanage.infrastructure.security;

import com.promanage.infrastructure.filter.RateLimitFilter;
import com.promanage.infrastructure.filter.SecurityHeadersFilter;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Spring Security Configuration
 * <p>
 * Configures Spring Security with JWT authentication, CORS, and authorization rules.
 * This configuration uses stateless session management suitable for REST APIs.
 * </p>
 *
 * @author ProManage Team
 * @since 2025-09-30
 */
@Slf4j
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true, jsr250Enabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    /**
     * Public endpoints that don't require authentication
     */
    private static final String[] PUBLIC_ENDPOINTS = {
            // Authentication endpoints
            "/api/v1/auth/login",
            "/api/v1/auth/register",
            "/auth/register",
            "/api/v1/auth/refresh",

            "/api/v1/auth/forgot-password",
            "/api/v1/auth/reset-password",
            "/api/v1/auth/forgot-password/send-code",
            "/api/v1/auth/forgot-password/reset",
            "/api/v1/auth/check-password-strength",

            // Public documentation
            "/api/public/**",

            // Health check and actuator
            "/actuator/health",
            "/actuator/info",

            // API Documentation (Swagger/OpenAPI)
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/v3/api-docs",
            "/v3/api-docs.yaml",
            "/v3/api-docs/**",
            "/swagger-resources/**",
            "/webjars/**",

            // Favicon
            "/favicon.ico",

            // Error page
            "/error",

            // WebSocket handshake carries JWT in query/subprotocol and is validated by the handler.
            "/ws/notifications"
    };

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    private final ProblemDetailAccessDeniedHandler problemDetailAccessDeniedHandler; // S5: RFC 9457 403 处理
    private final UserDetailsService userDetailsService; // Injected UserDetailsService
    private final RateLimitFilter rateLimitFilter; // Rate limiting filter
    private final SecurityHeadersFilter securityHeadersFilter; // Security headers filter
    private final PasswordEncoder passwordEncoder; // Password encoder from PasswordConfig

    @Value("${promanage.security.cors.allowed-origins}")
    private String[] allowedOrigins;

    /**
     * Fail-fast validation: CORS allowed-origins must not contain "*".
     * <p>
     * Combining {@code setAllowedOriginPatterns} with {@code allowCredentials(true)} and a
     * wildcard origin violates the CORS specification (MDN) and is flagged by OWASP.
     * Misconfiguration here would cause application startup to fail loudly rather than
     * silently exposing a permissive CORS policy.
     * </p>
     */
    @PostConstruct
    public void validateCorsConfig() {
        for (final String origin : allowedOrigins) {
            if ("*".equals(origin)) {
                throw new IllegalStateException(
                    "安全配置错误: CORS allowed-origins 不允许 '*'（配合 allowCredentials(true) 违反 CORS 规范）。"
                    + "请在 application-*.yml 中配置精确域名。");
            }
        }
    }


    /**
     * Configure HTTP security
     *
     * @param http HttpSecurity object
     * @return SecurityFilterChain
     * @throws Exception if configuration fails
     */
    @Bean
    public SecurityFilterChain securityFilterChain(final HttpSecurity http) throws Exception {
        log.info("Configuring Spring Security filter chain");

        http
                // Disable CSRF for stateless JWT authentication
                .csrf(AbstractHttpConfigurer::disable)

                // Configure CORS
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))

                // Configure exception handling
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint(jwtAuthenticationEntryPoint)
                        // S5: 补充 AccessDeniedHandler，使过滤器链抛出的 AccessDeniedException
                        // 走 RFC 9457 ProblemDetail 输出，而非 Spring 默认错误页（对齐 ADR 0004）
                        .accessDeniedHandler(problemDetailAccessDeniedHandler)
                )

                // Configure session management (stateless for JWT)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // Configure authorization rules
                .authorizeHttpRequests(auth -> auth
                        // Public endpoints
                        .requestMatchers(PUBLIC_ENDPOINTS).permitAll()

                        // Specific HTTP method permissions
                        .requestMatchers(HttpMethod.GET, "/api/v1/documents/public/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/v1/projects/public/**").permitAll()

                        // Admin-only endpoints
                        .requestMatchers("/api/v1/admin/**").hasRole("SUPER_ADMIN")
                        .requestMatchers("/api/v1/system/**").hasRole("SUPER_ADMIN")

                        // Manager and Admin can access certain endpoints
                        .requestMatchers("/api/v1/projects/*/settings/**").hasAnyRole("SUPER_ADMIN", "ORGANIZATION_ADMIN", "PROJECT_ADMIN")
                        .requestMatchers("/api/v1/workspaces/*/settings/**").hasAnyRole("SUPER_ADMIN", "ORGANIZATION_ADMIN", "PROJECT_ADMIN")

                        // All other requests require authentication
                        .anyRequest().authenticated()
                )

                // Add JWT authentication filter
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)

                // Add rate limiting filter (before JWT filter to rate limit auth endpoints too)
                .addFilterBefore(rateLimitFilter, JwtAuthenticationFilter.class)

                .addFilterBefore(securityHeadersFilter, RateLimitFilter.class)

                // Disable HTTP Basic authentication
                .httpBasic(AbstractHttpConfigurer::disable)

                // Disable form login
                .formLogin(AbstractHttpConfigurer::disable)

                // Disable logout (handled by client)
                .logout(AbstractHttpConfigurer::disable);

        log.info("Spring Security filter chain configured successfully");
        return http.build();
    }

    /**
     * Configure CORS
     *
     * @return CorsConfigurationSource
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        log.info("Configuring CORS");

        final CorsConfiguration configuration = new CorsConfiguration();

        // Allow specific origins (configure in application.yml for production)
        configuration.setAllowedOriginPatterns(Arrays.asList(allowedOrigins));

        // Allow all HTTP methods
        configuration.setAllowedMethods(Arrays.asList(
                HttpMethod.GET.name(),
                HttpMethod.POST.name(),
                HttpMethod.PUT.name(),
                HttpMethod.PATCH.name(),
                HttpMethod.DELETE.name(),
                HttpMethod.OPTIONS.name(),
                HttpMethod.HEAD.name()
        ));

        // Allow all headers
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Requested-With"));

        // Expose headers
        configuration.setExposedHeaders(Arrays.asList(
                "Authorization",
                "Content-Type",
                "X-Total-Count",
                "X-Page-Number",
                "X-Page-Size"
        ));

        // Allow credentials
        configuration.setAllowCredentials(true);

        // Cache CORS configuration for 1 hour
        configuration.setMaxAge(3600L);

        final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        log.info("CORS configured successfully");
        return source;
    }

    /**
     * Configure AuthenticationManager bean
     *
     * @param authenticationConfiguration AuthenticationConfiguration
     * @return AuthenticationManager
     * @throws Exception if configuration fails
     */
    @Bean
    public AuthenticationManager authenticationManager(
            final AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }


    /**
     * Configure AuthenticationProvider bean
     * <p>
     * Wires the UserDetailsService and PasswordEncoder together.
     * </p>
     *
     * @return AuthenticationProvider
     */
    @Bean
    public AuthenticationProvider authenticationProvider() {
        final DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder);
        return authProvider;
    }
}
