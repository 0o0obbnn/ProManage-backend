package com.promanage.infrastructure.filter;

import com.promanage.common.annotation.Idempotent;
import com.promanage.infrastructure.interceptor.CachedResponse;
import com.promanage.infrastructure.interceptor.IdempotencyStore;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.time.Duration;

/**
 * 幂等键过滤器（M0-07 / ADR0004 §5）。
 * <p>
 * 仅对标注 {@link Idempotent} 的 Controller 方法生效。请求携带 {@code Idempotency-Key}
 * 头时，以 {@code (用户 + 端点 + key)} 去重：
 * <ul>
 *   <li>首次请求：占位（SETNX）→ 执行业务 → 缓存响应快照；</li>
 *   <li>重复请求：命中缓存 → 直接回放首次响应，不进入 Controller。</li>
 * </ul>
 * 未携带 key 头时不保证幂等（向后兼容）。Redis 不可用时整体降级为放行（见 {@link IdempotencyStore}）。
 * </p>
 * <p>
 * 用 {@link ContentCachingResponseWrapper} 包装响应以捕获首次响应体供回放。
 * handler 注解判定通过 {@link RequestMappingHandlerMapping} 解析（过滤器在 handler 解析前执行）。
 * </p>
 *
 * @author ProManage Team
 * @since M0-07
 */
@Slf4j
@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String IDEMPOTENCY_HEADER = "Idempotency-Key";
    private static final String KEY_PREFIX = "idem:";

    private final ObjectProvider<IdempotencyStore> storeProvider;
    private final ObjectProvider<RequestMappingHandlerMapping> handlerMappingProvider;

    public IdempotencyFilter(final ObjectProvider<IdempotencyStore> storeProvider,
                             @Qualifier("requestMappingHandlerMapping") final ObjectProvider<RequestMappingHandlerMapping> handlerMappingProvider) {
        super();
        this.storeProvider = storeProvider;
        this.handlerMappingProvider = handlerMappingProvider;
        if (storeProvider.getIfAvailable() == null) {
            log.info("IdempotencyStore 不可用，幂等过滤器降级为放行（Redis 未配置或测试切片）");
        }
    }

    @Override
    protected void doFilterInternal(final HttpServletRequest request, final HttpServletResponse response, final FilterChain filterChain) throws java.io.IOException, jakarta.servlet.ServletException {
        final IdempotencyStore store = storeProvider.getIfAvailable();
        if (store == null) {
            // Store 不可用（Redis 未配置 / 测试切片）：降级放行，幂等不生效
            filterChain.doFilter(request, response);
            return;
        }
        final Idempotent annotation = resolveAnnotation(request);
        // 未标注 @Idempotent，或非 Controller 方法：直接放行
        if (annotation == null) {
            filterChain.doFilter(request, response);
            return;
        }

        final String idempotencyKey = request.getHeader(IDEMPOTENCY_HEADER);
        // 未传 key，不保证幂等（向后兼容）
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }

        final String cacheKey = buildCacheKey(request, idempotencyKey);
        final Duration ttl = Duration.parse(annotation.ttl());

        // 重复请求：命中已缓存的首次响应，直接回放，不进入 Controller
        final CachedResponse cached = store.getCachedResponse(cacheKey);
        if (cached != null) {
            replay(response, cached);
            log.debug("幂等命中，回放首次响应: key={}, status={}", cacheKey, cached.status());
            return;
        }

        // 首次请求占位（SETNX 原子占位，防并发双写）
        final boolean acquired = store.tryAcquire(cacheKey, ttl);
        if (!acquired) {
            // 占位已存在但响应未就绪：并发重试击中占位标记，返回 409
            log.warn("幂等占位已存在但响应未就绪，返回 409: key={}", cacheKey);
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.getWriter().write("{\"code\":409,\"detail\":\"请求正在处理中，请勿重复提交\"}");
            return;
        }

        // 包装响应以捕获首次响应体
        final ContentCachingResponseWrapper wrapper = wrap(response);
        try {
            filterChain.doFilter(request, wrapper);
        } catch (Exception ex) {
            // 业务异常：释放占位，允许后续重试
            store.release(cacheKey);
            log.debug("业务异常，释放幂等占位以允许重试: key={}", cacheKey);
            throw ex;
        }

        // 缓存首次响应快照并回写到真实响应
        final byte[] body = wrapper.getContentAsByteArray();
        final int status = wrapper.getStatus();
        if (status >= 500) {
            // 5xx 视为可重试的瞬时失败：释放占位，不缓存响应，允许客户端用相同 key 重试
            store.release(cacheKey);
            log.warn("首次响应为 5xx，释放幂等占位以允许重试（不缓存）: key={}, status={}", cacheKey, status);
            wrapper.copyBodyToResponse();
            return;
        }
        final CachedResponse snapshot = new CachedResponse(status, wrapper.getContentType(), body);
        store.cacheResponse(cacheKey, snapshot, ttl);
        log.debug("已缓存首次响应: key={}, status={}, bytes={}", cacheKey, status, body.length);
        wrapper.copyBodyToResponse();
    }

    /**
     * 解析请求对应的 Controller 方法上的 @Idempotent 注解。
     * 过滤器在 Spring MVC handler 解析前执行，故需主动查询 RequestMappingHandlerMapping。
     */
    private Idempotent resolveAnnotation(final HttpServletRequest request) {
        final RequestMappingHandlerMapping handlerMapping = handlerMappingProvider.getIfAvailable();
        if (handlerMapping == null) {
            return null;
        }
        try {
            final HandlerExecutionChain chain = handlerMapping.getHandler(request);
            if (chain != null && chain.getHandler() instanceof HandlerMethod handlerMethod) {
                return AnnotatedElementUtils.findMergedAnnotation(handlerMethod.getMethod(), Idempotent.class);
            }
        } catch (Exception e) {
            log.trace("解析 handler 注解失败（非 MVC 请求或无匹配），跳过幂等判定", e);
        }
        return null;
    }

    private String buildCacheKey(final HttpServletRequest request, final String idempotencyKey) {
        return KEY_PREFIX + currentUserIdentifier() + ":" + request.getMethod() + ":" + request.getRequestURI() + ":" + idempotencyKey;
    }

    private String currentUserIdentifier() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getName() != null) {
            return auth.getName();
        }
        return "anonymous";
    }

    private ContentCachingResponseWrapper wrap(final HttpServletResponse response) {
        if (response instanceof ContentCachingResponseWrapper existing) {
            return existing;
        }
        return new ContentCachingResponseWrapper(response);
    }

    private void replay(final HttpServletResponse response, final CachedResponse cached) throws java.io.IOException {
        response.setStatus(cached.status());
        if (cached.contentType() != null) {
            response.setContentType(cached.contentType());
        }
        if (cached.body().length > 0) {
            response.getOutputStream().write(cached.body());
        }
    }
}
