package com.promanage.infrastructure.interceptor;

import com.promanage.infrastructure.cache.CacheService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 幂等键存储抽象（M0-07 / ADR0004 §5）。
 * <p>
 * 基于 {@link CacheService}（Redis 可用时为 RedisCacheService，否则 NoOpCacheService）。
 * 用 {@code setIfAbsent}（Redis SETNX 原子语义）实现首次占位与去重判定，
 * 避免重复请求并发双写业务逻辑。
 * </p>
 * <p>
 * <b>Redis 不可用时降级</b>：CacheService 为 NoOp 时所有操作空转，
 * 幂等不生效（与「未传 key 不保证幂等」语义一致），仅记录一次警告。
 * </p>
 *
 * @author ProManage Team
 * @since M0-07
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyStore {

    /** 占位标记：表示请求正在处理中（首次请求占位，重复请求据此识别）。 */
    public static final String PROCESSING_MARKER = "__IDEMPOTENCY_PROCESSING__";

    private final ObjectProvider<CacheService> cacheServiceProvider;

    /**
     * 尝试为给定 key 占位（首次请求）。
     *
     * @return true 表示占位成功（应执行业务）；false 表示已存在（重复请求，应回放）
     */
    public boolean tryAcquire(final String key, final Duration ttl) {
        final CacheService cache = cache();
        if (cache == null) {
            return true; // Redis 不可用，放行（幂等降级）
        }
        final Boolean acquired = cache.putIfAbsent(key, PROCESSING_MARKER, ttl);
        return Boolean.TRUE.equals(acquired);
    }

    /**
     * 缓存首次响应，供后续重复请求回放。
     */
    public void cacheResponse(final String key, final CachedResponse response, final Duration ttl) {
        final CacheService cache = cache();
        if (cache == null) {
            return;
        }
        // 覆写占位标记为真实响应（同 key，set 为覆写）
        cache.set(key, response, ttl);
    }

    /**
     * 读取已缓存的响应（重复请求回放）。返回 null 表示未命中或仍在处理中。
     */
    public CachedResponse getCachedResponse(final String key) {
        final CacheService cache = cache();
        if (cache == null) {
            return null;
        }
        final Object raw = cache.get(key);
        if (raw instanceof CachedResponse cached) {
            return cached;
        }
        return null;
    }

    /**
     * 判断 key 是否已占位（重复请求识别，与 getCachedResponse 区分：占位但响应未就绪）。
     */
    public boolean isHeld(final String key) {
        final CacheService cache = cache();
        return cache != null && PROCESSING_MARKER.equals(cache.get(key));
    }

    /**
     * 释放占位（业务执行失败时回滚占位，允许后续重试）。
     */
    public void release(final String key) {
        final CacheService cache = cache();
        if (cache == null) {
            return;
        }
        cache.delete(key);
    }

    private CacheService cache() {
        return cacheServiceProvider.getIfAvailable();
    }
}
