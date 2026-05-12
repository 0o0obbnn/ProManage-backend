package com.promanage.infrastructure.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 安全配置验证器
 * <p>
 * 在系统启动时检查关键安全配置，防止使用不安全的默认值或弱密钥。
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-09
 */
@Slf4j
@Component
public class SecurityConfigurationValidator implements ApplicationRunner {

    @Value("${jwt.secret:${promanage.security.jwt.secret:}}")
    private String jwtSecret;

    @Value("${spring.datasource.password:}")
    private String dbPassword;

    @Value("${spring.profiles.active:dev}")
    private String activeProfile;

    @Override
    public void run(ApplicationArguments args) {
        log.info("开始进行安全配置验证, 当前环境: {}", activeProfile);

        // 1. 验证 JWT 密钥
        validateJwtSecret();

        // 2. 验证数据库密码 (仅在非开发环境强制要求)
        if (!"dev".equals(activeProfile) && !"test".equals(activeProfile)) {
            validateProductionSecrets();
        }

        log.info("安全配置验证通过");
    }

    private void validateJwtSecret() {
        if (!StringUtils.hasText(jwtSecret)) {
            log.error("JWT_SECRET 未配置");
            throw new IllegalStateException("JWT_SECRET must be configured");
        }

        // 密钥长度检查 (HMAC-SHA256 建议至少 256 位，即 32 字节)
        if (jwtSecret.length() < 32) {
            log.error("JWT_SECRET 长度不足: {} 字符", jwtSecret.length());
            throw new IllegalStateException(
                "JWT_SECRET must be at least 32 characters for security. Current length: " + jwtSecret.length());
        }

        // 默认值检查
        String lowerSecret = jwtSecret.toLowerCase();
        if (lowerSecret.contains("your-secret-key") ||
            lowerSecret.contains("change-me") ||
            lowerSecret.contains("promanage-secret") ||
            lowerSecret.contains("promanage-backend-dev-jwt-secret") ||
            lowerSecret.contains("123456")) {
            log.error("JWT_SECRET 使用了不安全的默认值或常用弱密码");
            throw new IllegalStateException(
                "JWT_SECRET appears to be an insecure default value. Please set a strong, unique secret.");
        }
    }

    private void validateProductionSecrets() {
        // 生产环境不允许使用默认数据库密码
        if ("postgres".equals(dbPassword) || "promanage".equals(dbPassword) || "root".equals(dbPassword)) {
            log.warn("检测到生产环境可能使用了弱数据库密码，请确保已通过环境变量覆盖配置");
            // 在某些极其严格的项目中，这里可以直接抛出异常
        }
    }
}
