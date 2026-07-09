package com.promanage.api.testconfig;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Testcontainers PostgreSQL 配置（TD-07）。
 * <p>
 * 在 test profile 下自动启动一个 PostgreSQL 15 容器，注入 datasource 属性
 * （DB_HOST/DB_PORT/DB_NAME/DB_USERNAME/DB_PASSWORD），使 application-test.yml
 * 能连接到真实 PG 并跑完整 Flyway 迁移（classpath:db/migration）。
 * </p>
 * <p>
 * 这消除了迁移 bug 的测试盲区：之前 test profile 用手写的 test-migration schema，
 * Flyway 迁移 bug（如 V2.0.24 MySQL 语法、V2.0.25 PK 碰撞）完全不被捕获。
 * </p>
 * <p>
 * 容器生命周期：由 @Container（JUnit5）管理，每个测试类共享一个容器实例（@TestConfiguration + static）。
 * <b>必须显式启用</b>：仅当 spring.test.testcontainers.enabled=true 时激活（matchIfMissing=false），
 * 避免无 Docker 环境下 mvn test 硬崩溃。使用 Testcontainers 的测试类应同时标注
 * @EnabledIfSystemProperty(named="spring.test.testcontainers.enabled", matches="true")。
 * </p>
 *
 * @author ProManage Team
 * @since 2.0.26
 */
@TestConfiguration
@Testcontainers
@ConditionalOnProperty(name = "spring.test.testcontainers.enabled", havingValue = "true", matchIfMissing = false)
public class TestcontainersConfig {

    @Container
    public static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:15-alpine")
            .withDatabaseName("promanage_test")
            .withUsername("test")
            .withPassword("test")
            .withReuse(true); // 复用容器（需 ~/.testcontainers.properties 启用 testcontainers.reuse.enable=true）

    static {
        // 启动容器并注入 system properties（供 application-test.yml 的 ${DB_HOST} 等占位符解析）
        postgres.start();
        System.setProperty("DB_HOST", postgres.getHost());
        System.setProperty("DB_PORT", postgres.getMappedPort(5432).toString());
        System.setProperty("DB_NAME", postgres.getDatabaseName());
        System.setProperty("DB_USERNAME", postgres.getUsername());
        System.setProperty("DB_PASSWORD", postgres.getPassword());
    }

    @Bean
    public PostgreSQLContainer<?> postgresContainer() {
        return postgres;
    }
}
