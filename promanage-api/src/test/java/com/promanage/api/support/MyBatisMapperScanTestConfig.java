package com.promanage.api.support;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.promanage.infrastructure.security.JwtAuthenticationEntryPoint;
import com.promanage.infrastructure.security.JwtAuthenticationFilter;
import com.promanage.infrastructure.security.JwtTokenProvider;
import com.promanage.infrastructure.security.TokenBlacklistService;
import com.promanage.infrastructure.security.ProblemDetailAccessDeniedHandler;
import com.promanage.infrastructure.filter.RateLimitFilter;
import com.promanage.infrastructure.filter.SecurityHeadersFilter;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.sql.DataSource;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@TestConfiguration
public class MyBatisMapperScanTestConfig {

    @Bean
    public SqlSessionFactory sqlSessionFactory() {
        Configuration configuration = new Configuration();
        configuration.setEnvironment(new Environment("test", new JdbcTransactionFactory(), mock(DataSource.class)));
        SqlSessionFactory sqlSessionFactory = mock(SqlSessionFactory.class);
        when(sqlSessionFactory.getConfiguration()).thenReturn(configuration);
        return sqlSessionFactory;
    }

    @Bean
    public RedisTemplate<String, String> redisTemplate() {
        return mock(RedisTemplate.class);
    }

    @Bean
    public JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint(ObjectMapper objectMapper) {
        return new JwtAuthenticationEntryPoint(objectMapper);
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(
            JwtTokenProvider jwtTokenProvider,
            UserDetailsService userDetailsService,
            TokenBlacklistService tokenBlacklistService) {
        return new JwtAuthenticationFilter(jwtTokenProvider, userDetailsService, tokenBlacklistService);
    }

    @Bean
    public UserDetailsService userDetailsService() {
        return mock(UserDetailsService.class);
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return mock(PasswordEncoder.class);
    }

    // SP-7 阶段1: 补齐 SecurityConfig 构造依赖的 bean（@WebMvcTest 默认不扫 @Component，导致 58 errors）
    @Bean
    public ProblemDetailAccessDeniedHandler problemDetailAccessDeniedHandler() {
        return mock(ProblemDetailAccessDeniedHandler.class);
    }

    @Bean
    public RateLimitFilter rateLimitFilter() throws Exception {
        return passthroughFilter(RateLimitFilter.class);
    }

    @Bean
    public SecurityHeadersFilter securityHeadersFilter() throws Exception {
        return passthroughFilter(SecurityHeadersFilter.class);
    }

    @Bean
    public JwtTokenProvider jwtTokenProvider() {
        return mock(JwtTokenProvider.class);
    }

    @Bean
    public TokenBlacklistService tokenBlacklistService() {
        return mock(TokenBlacklistService.class);
    }

    /** SP-7: mock 的 Filter 必须透传请求,否则 @WebMvcTest 请求被吞、controller 不执行(空响应) */
    private <T extends Filter> T passthroughFilter(Class<T> clazz) throws Exception {
        T f = mock(clazz);
        doAnswer(inv -> {
            try {
                ((FilterChain) inv.getArgument(2)).doFilter(
                        (jakarta.servlet.ServletRequest) inv.getArgument(0),
                        (jakarta.servlet.ServletResponse) inv.getArgument(1));
            } catch (java.io.IOException | jakarta.servlet.ServletException e) {
                throw new RuntimeException(e);
            }
            return null;
        }).when(f).doFilter(any(), any(), any());
        return f;
    }
}
