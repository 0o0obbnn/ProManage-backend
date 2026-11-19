package com.promanage.infrastructure.cache;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis Cache Service Implementation
 * <p>
 * Provides Redis-based cache operations implementation.
 * </p>
 *
 * @author ProManage Team
 * @since 2025-10-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(RedisTemplate.class)
public class RedisCacheService implements CacheService {

    private final RedisTemplate<String, Object> redisTemplate;

    // ==================== String Operations ====================

    @Override
    public void set(final String key, final Object value) {
        redisTemplate.opsForValue().set(key, value);
    }

    @Override
    public void set(final String key, final Object value, final Duration timeout) {
        redisTemplate.opsForValue().set(key, value, timeout);
    }

    @Override
    public void set(final String key, final Object value, final long timeout, final TimeUnit timeUnit) {
        redisTemplate.opsForValue().set(key, value, timeout, timeUnit);
    }

    @Override
    public Boolean putIfAbsent(final String key, final Object value) {
        return redisTemplate.opsForValue().setIfAbsent(key, value);
    }

    @Override
    public Boolean putIfAbsent(final String key, final Object value, final Duration timeout) {
        return redisTemplate.opsForValue().setIfAbsent(key, value, timeout);
    }

    @Override
    public Object get(final String key) {
        return redisTemplate.opsForValue().get(key);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(final String key, Class<T> clazz) {
        final Object value = get(key);
        if (value == null) {
            return null;
        }
        return (T) value;
    }

    @Override
    public Object getAndDelete(final String key) {
        return redisTemplate.opsForValue().getAndDelete(key);
    }

    // ==================== Key Operations ====================

    @Override
    public Boolean delete(final String key) {
        return redisTemplate.delete(key);
    }

    @Override
    public Long delete(final Collection<String> keys) {
        return redisTemplate.delete(keys);
    }

    @Override
    public Boolean exists(final String key) {
        return redisTemplate.hasKey(key);
    }

    @Override
    public Boolean expire(final String key, final Duration timeout) {
        return redisTemplate.expire(key, timeout);
    }

    @Override
    public Boolean expire(final String key, final long timeout, final TimeUnit timeUnit) {
        return redisTemplate.expire(key, timeout, timeUnit);
    }

    @Override
    public Long getExpire(final String key) {
        return redisTemplate.getExpire(key);
    }

    @Override
    public Boolean persist(final String key) {
        return redisTemplate.persist(key);
    }

    // ==================== Hash Operations ====================

    @Override
    public void hSet(final String key, final String field, final Object value) {
        redisTemplate.opsForHash().put(key, field, value);
    }

    @Override
    public Object hGet(final String key, final String field) {
        return redisTemplate.opsForHash().get(key, field);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T hGet(final String key, final String field, Class<T> clazz) {
        final Object value = hGet(key, field);
        if (value == null) {
            return null;
        }
        return (T) value;
    }

    @Override
    public Map<Object, Object> hGetAll(final String key) {
        return redisTemplate.opsForHash().entries(key);
    }

    @Override
    public void hSetAll(final String key, final Map<String, Object> map) {
        redisTemplate.opsForHash().putAll(key, map);
    }

    @Override
    public Long hDelete(final String key, final Object... fields) {
        return redisTemplate.opsForHash().delete(key, fields);
    }

    @Override
    public Boolean hExists(final String key, final String field) {
        return redisTemplate.opsForHash().hasKey(key, field);
    }

    // ==================== List Operations ====================

    @Override
    public Long lPush(final String key, final Object value) {
        return redisTemplate.opsForList().leftPush(key, value);
    }

    @Override
    public Long lPushAll(final String key, final Object... values) {
        return redisTemplate.opsForList().leftPushAll(key, values);
    }

    @Override
    public Object lPop(final String key) {
        return redisTemplate.opsForList().leftPop(key);
    }

    @Override
    public List<Object> lRange(final String key, final long start, final long end) {
        return redisTemplate.opsForList().range(key, start, end);
    }

    @Override
    public Long lSize(final String key) {
        return redisTemplate.opsForList().size(key);
    }

    // ==================== Set Operations ====================

    @Override
    public Long sAdd(final String key, final Object... values) {
        return redisTemplate.opsForSet().add(key, values);
    }

    @Override
    public Set<Object> sMembers(final String key) {
        return redisTemplate.opsForSet().members(key);
    }

    @Override
    public Boolean sIsMember(final String key, final Object value) {
        return redisTemplate.opsForSet().isMember(key, value);
    }

    @Override
    public Long sRemove(final String key, final Object... values) {
        return redisTemplate.opsForSet().remove(key, values);
    }

    @Override
    public Long sSize(final String key) {
        return redisTemplate.opsForSet().size(key);
    }

    // ==================== Sorted Set Operations ====================

    @Override
    public Boolean zAdd(final String key, final Object value, final double score) {
        return redisTemplate.opsForZSet().add(key, value, score);
    }

    @Override
    public Set<Object> zRangeByScore(final String key, final double min, final double max) {
        return redisTemplate.opsForZSet().rangeByScore(key, min, max);
    }

    @Override
    public Long zRemove(final String key, final Object... values) {
        return redisTemplate.opsForZSet().remove(key, values);
    }

    @Override
    public Long zSize(final String key) {
        return redisTemplate.opsForZSet().size(key);
    }

    // ==================== Pattern Operations ====================

    @Override
    public Set<String> keys(final String pattern) {
        return redisTemplate.keys(pattern);
    }

    @Override
    public Long deleteByPattern(final String pattern) {
        final Set<String> keys = keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            return delete(keys);
        }
        return 0L;
    }

    @Override
    public Long increment(final String key, final long delta) {
        return redisTemplate.opsForValue().increment(key, delta);
    }
}
