package com.promanage.service.impl;

import com.promanage.infrastructure.cache.CacheService;
import com.promanage.service.entity.Document;
import com.promanage.service.mapper.DocumentMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DocumentViewCountServiceImpl 单元测试")
class DocumentViewCountServiceImplTest {

    private static final Long DOC_ID = 1L;
    private static final String TOTAL_KEY = "document:viewcount:1";
    private static final String DOC_CACHE_KEY = "documents::1";

    @Mock
    private DocumentMapper documentMapper;

    @Mock
    private CacheService cacheService;

    @InjectMocks
    private DocumentViewCountServiceImpl service;

    private String dailyKey(int daysAgo) {
        return "document:viewcount:daily:" + DOC_ID + ":" + LocalDate.now().minusDays(daysAgo);
    }

    @Test
    @DisplayName("incrementViewCount 缓存命中路径：递增总计数与日计数并刷新日键 TTL，不触库")
    void incrementViewCountHappyPath() {
        when(cacheService.increment(TOTAL_KEY, 1L)).thenReturn(5L);

        service.incrementViewCount(DOC_ID);

        verify(cacheService).increment(TOTAL_KEY, 1L);
        verify(cacheService).increment(dailyKey(0), 1L);
        verify(cacheService).expire(eq(dailyKey(0)), eq(Duration.ofDays(8)));
        // 非阈值不落库、不失效文档缓存、不走 DB 兜底
        verify(cacheService, never()).set(anyString(), any(), any(Duration.class));
        verifyNoInteractions(documentMapper);
        verify(cacheService, never()).delete(anyString());
    }

    @Test
    @DisplayName("incrementViewCount 缓存 miss：以 DB 当前值+1 初始化总计数并写回 30 天 TTL")
    void incrementViewCountCacheMissInitializesFromDb() {
        when(cacheService.increment(TOTAL_KEY, 1L)).thenReturn(null);
        Document document = new Document();
        document.setId(DOC_ID);
        document.setViewCount(41);
        when(documentMapper.selectById(DOC_ID)).thenReturn(document);

        service.incrementViewCount(DOC_ID);

        ArgumentCaptor<Object> valueCaptor = ArgumentCaptor.forClass(Object.class);
        ArgumentCaptor<Duration> ttlCaptor = ArgumentCaptor.forClass(Duration.class);
        verify(cacheService).set(eq(TOTAL_KEY), valueCaptor.capture(), ttlCaptor.capture());
        assertThat(valueCaptor.getValue()).isEqualTo(42L);
        assertThat(ttlCaptor.getValue()).isEqualTo(Duration.ofDays(30));
        verify(cacheService).increment(dailyKey(0), 1L);
        verify(cacheService).expire(eq(dailyKey(0)), eq(Duration.ofDays(8)));
        // 42 非阈值，不落库
        verify(documentMapper, never()).updateById(any(Document.class));
    }

    @Test
    @DisplayName("incrementViewCount 达到 100 阈值：异步落库总计数并失效文档缓存")
    void incrementViewCountPersistsAtThreshold() {
        when(cacheService.increment(TOTAL_KEY, 1L)).thenReturn(100L);
        when(documentMapper.updateById(any(Document.class))).thenReturn(1);

        service.incrementViewCount(DOC_ID);

        ArgumentCaptor<Document> docCaptor = ArgumentCaptor.forClass(Document.class);
        verify(documentMapper).updateById(docCaptor.capture());
        assertThat(docCaptor.getValue().getId()).isEqualTo(DOC_ID);
        assertThat(docCaptor.getValue().getViewCount()).isEqualTo(100);
        verify(cacheService).delete(DOC_CACHE_KEY);
    }

    @Test
    @DisplayName("incrementViewCount Redis 异常：降级走 DB incrementViewCount")
    void incrementViewCountFallsBackToDbOnCacheError() {
        when(cacheService.increment(TOTAL_KEY, 1L)).thenThrow(new RuntimeException("redis down"));

        service.incrementViewCount(DOC_ID);

        verify(documentMapper).incrementViewCount(DOC_ID);
        verify(cacheService, never()).increment(eq(dailyKey(0)), anyLong());
    }

    @Test
    @DisplayName("incrementViewCount Redis 与 DB 兜底均异常：异常被吞掉不上抛")
    void incrementViewCountSwallowsDoubleFailure() {
        when(cacheService.increment(TOTAL_KEY, 1L)).thenThrow(new RuntimeException("redis down"));
        doThrow(new RuntimeException("db down")).when(documentMapper).incrementViewCount(DOC_ID);

        assertThatCode(() -> service.incrementViewCount(DOC_ID)).doesNotThrowAnyException();

        verify(documentMapper).incrementViewCount(DOC_ID);
    }

    @Test
    @DisplayName("getWeeklyViewCount 累加近 7 天日粒度缓存值")
    void getWeeklyViewCountSumsSevenDailyKeys() {
        when(cacheService.get(anyString(), eq(Long.class))).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            if (key.equals(dailyKey(0))) return 3L;
            if (key.equals(dailyKey(1))) return 5L;
            if (key.equals(dailyKey(6))) return 2L;
            return null; // 其余日期无浏览记录
        });

        int weekly = service.getWeeklyViewCount(DOC_ID);

        assertThat(weekly).isEqualTo(10);
        verifyNoInteractions(documentMapper);
    }

    @Test
    @DisplayName("getWeeklyViewCount Redis 异常：按总浏览量 30% 估算")
    void getWeeklyViewCountFallsBackToDbEstimate() {
        when(cacheService.get(anyString(), eq(Long.class))).thenThrow(new RuntimeException("redis down"));
        Document document = new Document();
        document.setId(DOC_ID);
        document.setViewCount(200);
        when(documentMapper.selectById(DOC_ID)).thenReturn(document);

        int weekly = service.getWeeklyViewCount(DOC_ID);

        assertThat(weekly).isEqualTo(60);
    }

    @Test
    @DisplayName("getWeeklyViewCount Redis 异常且文档不存在：返回 0")
    void getWeeklyViewCountReturnsZeroWhenDocumentMissing() {
        when(cacheService.get(anyString(), eq(Long.class))).thenThrow(new RuntimeException("redis down"));
        when(documentMapper.selectById(DOC_ID)).thenReturn(null);

        assertThat(service.getWeeklyViewCount(DOC_ID)).isZero();
    }

    @Test
    @DisplayName("getViewCount 缓存命中：返回缓存值")
    void getViewCountReturnsCachedValue() {
        when(cacheService.get(TOTAL_KEY, Long.class)).thenReturn(7L);

        assertThat(service.getViewCount(DOC_ID)).isEqualTo(7);
    }

    @Test
    @DisplayName("getViewCount 缓存未命中：返回 null（不降级 DB）")
    void getViewCountReturnsNullOnCacheMiss() {
        when(cacheService.get(TOTAL_KEY, Long.class)).thenReturn(null);

        assertThat(service.getViewCount(DOC_ID)).isNull();
        verifyNoInteractions(documentMapper);
    }

    @Test
    @DisplayName("getViewCount Redis 异常：降级返回 null 不上抛")
    void getViewCountReturnsNullOnCacheError() {
        when(cacheService.get(TOTAL_KEY, Long.class)).thenThrow(new RuntimeException("redis down"));

        assertThat(service.getViewCount(DOC_ID)).isNull();
    }

    @Test
    @DisplayName("asyncPersistViewCount 落库 0 行（文档已删除）：不失效文档缓存")
    void asyncPersistSkipsCacheEvictWhenNoRowUpdated() {
        when(documentMapper.updateById(any(Document.class))).thenReturn(0);

        service.asyncPersistViewCount(DOC_ID, 200L);

        ArgumentCaptor<Document> docCaptor = ArgumentCaptor.forClass(Document.class);
        verify(documentMapper).updateById(docCaptor.capture());
        assertThat(docCaptor.getValue().getId()).isEqualTo(DOC_ID);
        assertThat(docCaptor.getValue().getViewCount()).isEqualTo(200);
        verify(cacheService, never()).delete(anyString());
    }
}
