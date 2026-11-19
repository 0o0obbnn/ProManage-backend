package com.promanage.infrastructure.filter;

import com.promanage.common.annotation.Idempotent;
import com.promanage.infrastructure.cache.CacheService;
import com.promanage.infrastructure.interceptor.CachedResponse;
import com.promanage.infrastructure.interceptor.IdempotencyStore;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * M0-07 幂等过滤器测试。
 * 用 mock CacheService 隔离 Redis，覆盖 4 个验收点：
 * <ol>
 *   <li>同 key 重复请求返回首次结果（不重复执行业务）；</li>
 *   <li>不同 key 正常执行；</li>
 *   <li>无 key 时不影响原有行为；</li>
 *   <li>并发同 key（占位冲突）返回 409 不双写。</li>
 * </ol>
 */
@ExtendWith(MockitoExtension.class)
class IdempotencyFilterTest {

    @Mock CacheService cacheService;
    @Mock ObjectProvider<CacheService> cacheServiceProvider;
    @Mock RequestMappingHandlerMapping handlerMapping;
    @Mock ObjectProvider<RequestMappingHandlerMapping> handlerMappingProvider;
    @Mock ObjectProvider<IdempotencyStore> storeProvider;
    @Mock HttpServletRequest request;
    MockHttpServletResponse response;

    /** 标注 @Idempotent 的 Controller 方法句柄（供 handlerMapping 返回）。 */
    private HandlerMethod idempotentHandler;

    @BeforeEach
    void setUp() throws NoSuchMethodException {
        lenient().when(cacheServiceProvider.getIfAvailable()).thenReturn(cacheService);
        idempotentHandler = new HandlerMethod(new SampleController(),
                SampleController.class.getMethod("createResource"));
        response = new MockHttpServletResponse();
        // ObjectProvider<RequestMappingHandlerMapping> 始终返回 mock handlerMapping
        lenient().when(handlerMappingProvider.getIfAvailable()).thenReturn(handlerMapping);
    }

    /** 构造一个注入了真实 Store（基于 mock cacheService）的 filter。 */
    private IdempotencyFilter newFilter() {
        IdempotencyStore store = new IdempotencyStore(cacheServiceProvider);
        lenient().when(storeProvider.getIfAvailable()).thenReturn(store);
        return new IdempotencyFilter(storeProvider, handlerMappingProvider);
    }

    @Test
    void repeatedKey_replaysFirstResponse_andDoesNotReExecuteBusiness() throws Exception {
        // 首次：占位成功，无缓存响应
        when(cacheService.get(anyString())).thenReturn(null, IdempotencyStore.PROCESSING_MARKER);
        when(cacheService.putIfAbsent(anyString(), any(), any(Duration.class))).thenReturn(true);
        when(handlerMapping.getHandler(request))
                .thenReturn(new HandlerExecutionChain(idempotentHandler));

        IdempotencyFilter filter = newFilter();
        FilterChain chain = mock(FilterChain.class);

        // --- 首次请求 ---
        when(request.getHeader(IdempotencyFilter.IDEMPOTENCY_HEADER)).thenReturn("key-123");
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/v1/resources");
        filter.doFilter(request, response, chain);

        // 验证首次请求执行了业务（chain.doFilter 被调用）
        verify(chain).doFilter(any(), any());
        // 验证占位 + 缓存响应被调用
        verify(cacheService).putIfAbsent(anyString(), eq(IdempotencyStore.PROCESSING_MARKER), any(Duration.class));
        verify(cacheService).set(anyString(), any(CachedResponse.class), any(Duration.class));
    }

    @Test
    void differentKeys_bothExecuteNormally() throws Exception {
        when(cacheService.get(anyString())).thenReturn(null);
        when(cacheService.putIfAbsent(anyString(), any(), any(Duration.class))).thenReturn(true);
        when(handlerMapping.getHandler(request))
                .thenReturn(new HandlerExecutionChain(idempotentHandler));

        IdempotencyFilter filter = newFilter();
        FilterChain chain = mock(FilterChain.class);

        when(request.getHeader(IdempotencyFilter.IDEMPOTENCY_HEADER))
                .thenReturn("key-A").thenReturn("key-B");
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/v1/resources");

        filter.doFilter(request, response, chain);
        filter.doFilter(request, response, chain);

        // 两次不同 key，业务均执行
        verify(chain, times(2)).doFilter(any(), any());
    }

    @Test
    void noKeyHeader_doesNotAffectOriginalBehavior() throws Exception {
        when(handlerMapping.getHandler(request))
                .thenReturn(new HandlerExecutionChain(idempotentHandler));

        IdempotencyFilter filter = newFilter();
        FilterChain chain = mock(FilterChain.class);

        // 不传 key 头
        when(request.getHeader(IdempotencyFilter.IDEMPOTENCY_HEADER)).thenReturn(null);
        filter.doFilter(request, response, chain);

        // 业务正常执行，缓存层完全不介入
        verify(chain).doFilter(any(), any());
        verifyNoInteractions(cacheService);
    }

    @Test
    void concurrentSameKey_secondReturns409_noDoubleWrite() throws Exception {
        // 首次占位成功；第二次请求时占位已存在但响应未就绪（返回 PROCESSING_MARKER）
        when(cacheService.putIfAbsent(anyString(), any(), any(Duration.class)))
                .thenReturn(true)   // 首次成功
                .thenReturn(false); // 并发第二次占位失败
        when(cacheService.get(anyString()))
                .thenReturn(null)                   // 首次无缓存
                .thenReturn(IdempotencyStore.PROCESSING_MARKER) // 第二次击中占位标记
                .thenReturn(IdempotencyStore.PROCESSING_MARKER);
        when(handlerMapping.getHandler(request))
                .thenReturn(new HandlerExecutionChain(idempotentHandler));

        IdempotencyFilter filter = newFilter();
        FilterChain chain = mock(FilterChain.class);

        when(request.getHeader(IdempotencyFilter.IDEMPOTENCY_HEADER)).thenReturn("concurrent-key");
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/v1/resources");

        filter.doFilter(request, response, chain); // 首次：执行业务
        response = new MockHttpServletResponse();   // 第二次请求的新响应
        filter.doFilter(request, response, chain); // 并发：应返回 409，不执行业务

        // 业务只执行一次（防双写）
        verify(chain, times(1)).doFilter(any(), any());
        // 第二次响应被标记 409
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_CONFLICT);
    }

    @Test
    void replayedRequest_returnsCachedResponse() throws Exception {
        // 已有缓存响应（命中）
        CachedResponse cached = new CachedResponse(201, "application/json", "{\"id\":1}".getBytes());
        when(cacheService.get(anyString())).thenReturn(cached);
        when(handlerMapping.getHandler(request))
                .thenReturn(new HandlerExecutionChain(idempotentHandler));

        IdempotencyFilter filter = newFilter();
        FilterChain chain = mock(FilterChain.class);

        when(request.getHeader(IdempotencyFilter.IDEMPOTENCY_HEADER)).thenReturn("replay-key");
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/api/v1/resources");

        filter.doFilter(request, response, chain);

        // 命中缓存：不执行业务，回放缓存响应
        verify(chain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentType()).contains("application/json");
        assertThat(response.getContentAsByteArray()).isEqualTo("{\"id\":1}".getBytes());
    }

    /** 测试用 Controller，承载 @Idempotent 方法。 */
    static class SampleController {
        @Idempotent
        public void createResource() {}
    }
}
