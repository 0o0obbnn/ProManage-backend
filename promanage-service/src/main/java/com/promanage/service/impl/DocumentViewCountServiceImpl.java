package com.promanage.service.impl;

import com.promanage.infrastructure.cache.CacheService;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.DocumentMapper;
import com.promanage.service.IDocumentViewCountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;

/**
 * 文档浏览计数服务实现类。
 * <p>
 * 基于缓存维护文档总浏览量与日粒度浏览量，支持阈值触发的异步落库，
 * 在缓存异常时自动降级到数据库路径以保证核心功能可用。
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentViewCountServiceImpl implements IDocumentViewCountService {

    private final DocumentMapper documentMapper;
    private final CacheService cacheService;

    private static final long VIEW_COUNT_PERSIST_THRESHOLD = 100L;
    private static final String VIEW_COUNT_CACHE_KEY_PREFIX = "document:viewcount:";

    @Override
    public void incrementViewCount(final Long documentId) {
        final String totalCacheKey = VIEW_COUNT_CACHE_KEY_PREFIX + documentId;
        final String today = LocalDate.now().toString();
        final String dailyCacheKey = VIEW_COUNT_CACHE_KEY_PREFIX + "daily:" + documentId + ":" + today;

        try {
            Long newViewCount = cacheService.increment(totalCacheKey, 1L);

            if (newViewCount == null) {
                final Document document = documentMapper.selectById(documentId);
                final Integer currentCount = (document != null && document.getViewCount() != null) ? document.getViewCount() : 0;
                newViewCount = (long) (currentCount + 1);
                cacheService.set(totalCacheKey, newViewCount, Duration.ofDays(30));
            }

            cacheService.increment(dailyCacheKey, 1L);
            cacheService.expire(dailyCacheKey, Duration.ofDays(8));

            if (newViewCount % VIEW_COUNT_PERSIST_THRESHOLD == 0) {
                asyncPersistViewCount(documentId, newViewCount);
            }

            log.debug("Incremented document view count, id={}, newCount={}", documentId, newViewCount);

        } catch (Exception e) {
            log.error("Redis failed to increment view count, falling back to DB, id={}", documentId, e);
            try {
                documentMapper.incrementViewCount(documentId);
            } catch (Exception dbError) {
                log.error("Database fallback for view count increment also failed, id={}", documentId, dbError);
            }
        }
    }

    @Override
    public int getWeeklyViewCount(final Long documentId) {
        log.debug("Getting weekly view count for documentId={}", documentId);
        final LocalDate today = LocalDate.now();
        int weekViewCount = 0;

        try {
            for (int i = 0; i < 7; i++) {
                final String dateKey = today.minusDays(i).toString();
                final String cacheKey = VIEW_COUNT_CACHE_KEY_PREFIX + "daily:" + documentId + ":" + dateKey;
                final Long dailyCount = cacheService.get(cacheKey, Long.class);
                if (dailyCount != null) {
                    weekViewCount += dailyCount.intValue();
                }
            }
        } catch (Exception e) {
            log.error("Failed to get weekly view count from Redis, falling back to DB estimate.", e);
            final Document document = documentMapper.selectById(documentId);
            if (document == null || document.getViewCount() == null) {
                return 0;
            }
            // Fallback: estimate as 30% of total views
            return (int) (document.getViewCount() * 0.3);
        }

        return weekViewCount;
    }

    @Override
    public Integer getViewCount(final Long documentId) {
        final String totalCacheKey = VIEW_COUNT_CACHE_KEY_PREFIX + documentId;
        try {
            final Long count = cacheService.get(totalCacheKey, Long.class);
            return count != null ? count.intValue() : null;
        } catch (Exception e) {
            log.error("Failed to get view count from Redis for documentId={}", documentId, e);
            return null;
        }
    }

    @Async
    protected void asyncPersistViewCount(final Long documentId, final Long viewCount) {
        try {
            log.info("Persisting document view count to DB, id={}, viewCount={}", documentId, viewCount);
            final Document document = new Document();
            document.setId(documentId);
            document.setViewCount(viewCount.intValue());

            final int updated = documentMapper.updateById(document);

            if (updated > 0) {
                log.debug("Successfully persisted view count, id={}, viewCount={}", documentId, viewCount);
                // Evict document cache to reflect new view count on next read
                final String cacheKey = "documents::" + documentId;
                cacheService.delete(cacheKey);
            } else {
                log.warn("Failed to persist view count, document may have been deleted, id={}", documentId);
            }
        } catch (Exception e) {
            log.error("Async persistence of view count failed, id={}, viewCount={}", documentId, viewCount, e);
        }
    }
}
