package com.promanage.infrastructure.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;

/**
 * Redis Configuration
 * <p>
 * Configures Redis connection, serialization, and cache manager.
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-02
 */
@Slf4j
@Configuration
@Profile("redis")
@ConditionalOnProperty(name = "spring.data.redis.host")
public class RedisConfig {

    /**
     * Configure RedisTemplate with Jackson2 JSON serialization
     *
     * @param connectionFactory Redis connection factory
     * @return RedisTemplate instance
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(final RedisConnectionFactory connectionFactory) {
        log.info("Initializing RedisTemplate with JSON serialization");

        final RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // Create ObjectMapper with JavaTimeModule
        final ObjectMapper objectMapper = secureObjectMapper();

        // Use GenericJackson2JsonRedisSerializer with custom ObjectMapper
        final GenericJackson2JsonRedisSerializer jackson2JsonRedisSerializer =
            new GenericJackson2JsonRedisSerializer(objectMapper);

        // String serializer for keys
        final StringRedisSerializer stringRedisSerializer = new StringRedisSerializer();

        // Set key serializer
        template.setKeySerializer(stringRedisSerializer);
        template.setHashKeySerializer(stringRedisSerializer);

        // Set value serializer
        template.setValueSerializer(jackson2JsonRedisSerializer);
        template.setHashValueSerializer(jackson2JsonRedisSerializer);

        template.afterPropertiesSet();

        log.info("RedisTemplate initialized successfully");
        return template;
    }

    /**
     * Configure CacheManager with default cache configuration
     *
     * @param connectionFactory Redis connection factory
     * @return CacheManager instance
     */
    @Bean
    public CacheManager cacheManager(final RedisConnectionFactory connectionFactory) {
        log.info("Initializing RedisCacheManager");

        // Create ObjectMapper with JavaTimeModule
        final ObjectMapper objectMapper = secureObjectMapper();

        // Create GenericJackson2JsonRedisSerializer with custom ObjectMapper
        final GenericJackson2JsonRedisSerializer jackson2JsonRedisSerializer =
            new GenericJackson2JsonRedisSerializer(objectMapper);

        // Default cache configuration
        final RedisCacheConfiguration config = RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofHours(1)) // Default 1 hour TTL
            .serializeKeysWith(
                RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer())
            )
            .serializeValuesWith(
                RedisSerializationContext.SerializationPair.fromSerializer(jackson2JsonRedisSerializer)
            )
            .disableCachingNullValues();

        final java.util.Map<String, RedisCacheConfiguration> cacheConfigs = new java.util.HashMap<>();
        cacheConfigs.put("inbox-list", config.entryTtl(Duration.ofSeconds(30)));
        cacheConfigs.put("dashboard", config.entryTtl(Duration.ofSeconds(60)));

        final RedisCacheManager cacheManager = RedisCacheManager.builder(connectionFactory)
            .cacheDefaults(config)
            .withInitialCacheConfigurations(cacheConfigs)
            .transactionAware()
            .build();

        log.info("RedisCacheManager initialized successfully");
        return cacheManager;
    }

    /**
     * 构建仅信任本项目与受信 JDK 类型的安全 ObjectMapper（安全修复 H8）。
     * <p>
     * 用 {@link BasicPolymorphicTypeValidator} 的包前缀白名单替换原先的
     * {@code LaissezFaireSubTypeValidator}（接受任意子类型），关闭多态反序列化
     * 实例化任意类的 RCE 风险面，同时保留对本项目 DTO 与常用 JDK 集合/时间类型的支持。
     * </p>
     */
    private static ObjectMapper secureObjectMapper() {
        final ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        objectMapper.registerModule(new JavaTimeModule());
        final BasicPolymorphicTypeValidator ptv = BasicPolymorphicTypeValidator.builder()
                .allowIfSubType("com.promanage.")
                .allowIfSubType("java.util.")
                .allowIfSubType("java.time.")
                .build();
        objectMapper.activateDefaultTyping(ptv, ObjectMapper.DefaultTyping.NON_FINAL);
        return objectMapper;
    }
}
