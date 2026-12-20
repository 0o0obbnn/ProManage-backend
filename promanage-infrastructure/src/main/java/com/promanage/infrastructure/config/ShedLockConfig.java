package com.promanage.infrastructure.config;

import net.javacrumbs.shedlock.provider.redis.spring.RedisLockProvider;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;

/**
 * ShedLock 配置（TD-01 / ADR-0005）
 * <p>
 * 使用 Redis 作为分布式锁存储，确保 {@code @SchedulerLock} 标注的定时任务
 * 在多实例环境下只被一个实例执行（如 OutboxRelay.relay()）。
 * </p>
 * <p>
 * 锁默认 TTL 60 秒（relay 间隔 5 秒，留足缓冲）。如 Redis 不可用，ShedLock
 * 会 fail-open（任务照常执行），此时退化为消费者侧幂等兜底（tb_event_consumed）。
 * </p>
 */
@Configuration
@EnableSchedulerLock(defaultLockAtMostFor = "PT60S")
public class ShedLockConfig {

    @Bean
    public RedisLockProvider lockProvider(final RedisConnectionFactory connectionFactory) {
        return new RedisLockProvider(connectionFactory, "promanage");
    }
}
