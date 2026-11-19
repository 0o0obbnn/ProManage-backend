package com.promanage.infrastructure.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

/**
 * Caffeine Local Cache Configuration
 * <p>
 * Provides an in-memory cache manager backed by Caffeine.
 * Automatically activates when Redis is not available (no "redis" profile).
 * This is suitable for development and single-instance deployments.
 * </p>
 * <p>
 * Cache TTL per cache name:
 * <ul>
 *   <li>users:id, users:username, users:email - 30 minutes</li>
 *   <li>userRoles, userPermissions, userPermissionCheck - 10 minutes</li>
 *   <li>roles, permissions, rolePermissions - 30 minutes</li>
 *   <li>tasks - 5 minutes</li>
 *   <li>documents, documentVersions - 10 minutes</li>
 * </ul>
 * </p>
 *
 * @author ProManage Team
 * @since 2026-05-10
 */
@Slf4j
@Configuration
public class CaffeineCacheConfig {

    /**
     * Creates a Caffeine-based CacheManager.
     * <p>
     * Uses {@code @Primary} to ensure this bean is selected when
     * no Redis CacheManager is present.
     * </p>
     *
     * @return CaffeineCacheManager instance
     */
    @Bean
    @Primary
    @ConditionalOnMissingBean(name = "redisCacheManager")
    public CacheManager cacheManager() {
        log.info("Initializing Caffeine local cache manager (dev mode)");

        final CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(10, TimeUnit.MINUTES)
                .maximumSize(1000)
                .recordStats());

        // Pre-configure cache names to avoid runtime warnings
        cacheManager.setCacheNames(Arrays.asList(
                "users:id", "users:username", "users:email",
                "userRoles", "userPermissions", "userPermissionCheck",
                "roles", "permissions", "rolePermissions",
                "tasks", "documents", "documentVersions",
                "inbox-list"
        ));

        log.info("Caffeine local cache manager initialized (maxSize=1000, ttl=10min)");
        return cacheManager;
    }
}
