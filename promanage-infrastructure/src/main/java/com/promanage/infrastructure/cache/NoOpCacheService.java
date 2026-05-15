package com.promanage.infrastructure.cache;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@ConditionalOnMissingBean(RedisTemplate.class)
public class NoOpCacheService implements CacheService {

    public NoOpCacheService() {
        log.warn("Redis unavailable — cache operations are no-ops");
    }

    @Override
    public void set(String key, Object value) {}

    @Override
    public void set(String key, Object value, Duration timeout) {}

    @Override
    public void set(String key, Object value, long timeout, TimeUnit timeUnit) {}

    @Override
    public Boolean setIfAbsent(String key, Object value) {
        return false;
    }

    @Override
    public Boolean setIfAbsent(String key, Object value, Duration timeout) {
        return false;
    }

    @Override
    public Object get(String key) {
        return null;
    }

    @Override
    public <T> T get(String key, Class<T> clazz) {
        return null;
    }

    @Override
    public Object getAndDelete(String key) {
        return null;
    }

    @Override
    public Boolean delete(String key) {
        return false;
    }

    @Override
    public Long delete(Collection<String> keys) {
        return 0L;
    }

    @Override
    public Boolean exists(String key) {
        return false;
    }

    @Override
    public Boolean expire(String key, Duration timeout) {
        return false;
    }

    @Override
    public Boolean expire(String key, long timeout, TimeUnit timeUnit) {
        return false;
    }

    @Override
    public Long getExpire(String key) {
        return -1L;
    }

    @Override
    public Boolean persist(String key) {
        return false;
    }

    @Override
    public void hSet(String key, String field, Object value) {}

    @Override
    public Object hGet(String key, String field) {
        return null;
    }

    @Override
    public <T> T hGet(String key, String field, Class<T> clazz) {
        return null;
    }

    @Override
    public Map<Object, Object> hGetAll(String key) {
        return Collections.emptyMap();
    }

    @Override
    public void hSetAll(String key, Map<String, Object> map) {}

    @Override
    public Long hDelete(String key, Object... fields) {
        return 0L;
    }

    @Override
    public Boolean hExists(String key, String field) {
        return false;
    }

    @Override
    public Long lPush(String key, Object value) {
        return 0L;
    }

    @Override
    public Long lPushAll(String key, Object... values) {
        return 0L;
    }

    @Override
    public Object lPop(String key) {
        return null;
    }

    @Override
    public List<Object> lRange(String key, long start, long end) {
        return Collections.emptyList();
    }

    @Override
    public Long lSize(String key) {
        return 0L;
    }

    @Override
    public Long sAdd(String key, Object... values) {
        return 0L;
    }

    @Override
    public Set<Object> sMembers(String key) {
        return Collections.emptySet();
    }

    @Override
    public Boolean sIsMember(String key, Object value) {
        return false;
    }

    @Override
    public Long sRemove(String key, Object... values) {
        return 0L;
    }

    @Override
    public Long sSize(String key) {
        return 0L;
    }

    @Override
    public Boolean zAdd(String key, Object value, double score) {
        return false;
    }

    @Override
    public Set<Object> zRangeByScore(String key, double min, double max) {
        return Collections.emptySet();
    }

    @Override
    public Long zRemove(String key, Object... values) {
        return 0L;
    }

    @Override
    public Long zSize(String key) {
        return 0L;
    }

    @Override
    public Set<String> keys(String pattern) {
        return Collections.emptySet();
    }

    @Override
    public Long deleteByPattern(String pattern) {
        return 0L;
    }

    @Override
    public Long increment(String key, long delta) {
        return 0L;
    }
}
