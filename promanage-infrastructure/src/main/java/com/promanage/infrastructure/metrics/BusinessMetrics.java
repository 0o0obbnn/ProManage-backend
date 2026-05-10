package com.promanage.infrastructure.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

/**
 * 业务 Metrics 注册工具类
 * 用于记录和跟踪关键业务指标
 */
@Slf4j
@Component
public class BusinessMetrics {

    private final MeterRegistry meterRegistry;
    
    // Counters for counting events
    private final ConcurrentMap<String, Counter> counters = new ConcurrentHashMap<>();
    
    // Timers for measuring operation duration
    private final ConcurrentMap<String, Timer> timers = new ConcurrentHashMap<>();
    
    // Gauges for measuring current values
    private final ConcurrentMap<String, Object> gauges = new ConcurrentHashMap<>();

    public BusinessMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    /**
     * 记录计数指标
     *
     * @param name 指标名称
     * @param tags 标签键值对（奇数为键，偶数为值）
     */
    public void incrementCounter(String name, String... tags) {
        Counter counter = counters.computeIfAbsent(name, n -> 
            Counter.builder(n)
                .tags(tags)
                .description("Counter for " + n)
                .register(meterRegistry)
        );
        counter.increment();
        log.debug("Incremented counter: {}", name);
    }

    /**
     * 记录计数指标（指定增量）
     *
     * @param name 指标名称
     * @param amount 增量
     * @param tags 标签键值对
     */
    public void incrementCounter(String name, double amount, String... tags) {
        Counter counter = counters.computeIfAbsent(name, n -> 
            Counter.builder(n)
                .tags(tags)
                .description("Counter for " + n)
                .register(meterRegistry)
        );
        counter.increment(amount);
        log.debug("Incremented counter: {} by {}", name, amount);
    }

    /**
     * 记录操作耗时
     *
     * @param name 指标名称
     * @param duration 耗时（毫秒）
     * @param tags 标签键值对
     */
    public void recordTimer(String name, long duration, String... tags) {
        Timer timer = timers.computeIfAbsent(name, n -> 
            Timer.builder(n)
                .tags(tags)
                .description("Timer for " + n)
                .register(meterRegistry)
        );
        timer.record(duration, TimeUnit.MILLISECONDS);
        log.debug("Recorded timer: {} = {}ms", name, duration);
    }

    /**
     * 记录操作耗时（自动计时）
     *
     * @param name 指标名称
     * @param operation 要执行的操作
     * @param tags 标签键值对
     * @param <T> 返回类型
     * @return 操作结果
     * @throws Exception 操作抛出的异常
     */
    public <T> T recordTimer(String name, TimedOperation<T> operation, String... tags) throws Exception {
        long startTime = System.currentTimeMillis();
        try {
            T result = operation.execute();
            long duration = System.currentTimeMillis() - startTime;
            recordTimer(name, duration, tags);
            return result;
        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            recordTimer(name, duration, tags);
            incrementCounter(name + "_error", tags);
            throw e;
        }
    }

    /**
     * 记录仪表盘指标
     *
     * @param name 指标名称
     * @param value 当前值
     * @param tags 标签键值对
     */
    public void recordGauge(String name, double value, String... tags) {
        // Remove old gauge if exists
        gauges.remove(name);
        
        // Register new gauge
        meterRegistry.gauge(name, tags, gauge, value);
        gauges.put(name, value);
        log.debug("Recorded gauge: {} = {}", name, value);
    }

    // ==================== 业务指标方法 ====================

    /**
     * API 请求计数
     */
    public void recordApiRequest(String endpoint, String method, String status, String statusCode) {
        incrementCounter("api.requests.total", 
            "endpoint", endpoint,
            "method", method,
            "status", status,
            "status_code", statusCode
        );
    }

    /**
     * API 响应时间
     */
    public void recordApiResponseTime(String endpoint, String method, long duration) {
        recordTimer("api.response.time", duration,
            "endpoint", endpoint,
            "method", method
        );
    }

    /**
     * 数据库查询计数
     */
    public void recordDbQuery(String operation, String table, long duration) {
        incrementCounter("db.queries.total",
            "operation", operation,
            "table", table
        );
        recordTimer("db.query.time", duration,
            "operation", operation,
            "table", table
        );
    }

    /**
     * 缓存命中
     */
    public void recordCacheHit(String cacheName, String key) {
        incrementCounter("cache.hits",
            "cache", cacheName
        );
    }

    /**
     * 缓存未命中
     */
    public void recordCacheMiss(String cacheName, String key) {
        incrementCounter("cache.misses",
            "cache", cacheName
        );
    }

    /**
     * 用户操作计数
     */
    public void recordUserAction(String action, String userId, String result) {
        incrementCounter("user.actions.total",
            "action", action,
            "result", result
        );
    }

    /**
     * 业务操作计数
     */
    public void recordBusinessOperation(String operation, String module, String result) {
        incrementCounter("business.operations.total",
            "operation", operation,
            "module", module,
            "result", result
        );
    }

    /**
     * 记录当前活跃用户数
     */
    public void recordActiveUsers(int count) {
        recordGauge("users.active", count);
    }

    /**
     * 记录当前项目数
     */
    public void recordProjectCount(int count) {
        recordGauge("projects.total", count);
    }

    /**
     * 记录当前任务数
     */
    public void recordTaskCount(int count) {
        recordGauge("tasks.total", count);
    }

    /**
     * 记录当前变更请求数
     */
    public void recordChangeRequestCount(int count) {
        recordGauge("change_requests.total", count);
    }

    /**
     * 记录当前通知数
     */
    public void recordNotificationCount(int count) {
        recordGauge("notifications.total", count);
    }

    /**
     * 记录异常
     */
    public void recordException(String exceptionType, String className, String methodName) {
        incrementCounter("exceptions.total",
            "type", exceptionType,
            "class", className,
            "method", methodName
        );
    }

    /**
     * 记录认证事件
     */
    public void recordAuthEvent(String event, String result) {
        incrementCounter("auth.events.total",
            "event", event,
            "result", result
        );
    }

    /**
     * 记录权限检查
     */
    public void recordPermissionCheck(String resource, String action, String result) {
        incrementCounter("permission.checks.total",
            "resource", resource,
            "action", action,
            "result", result
        );
    }

    /**
     * 记录 WebSocket 连接
     */
    public void recordWebSocketConnection(String event, String userId) {
        incrementCounter("websocket.connections.total",
            "event", event,
            "user_id", userId
        );
    }

    /**
     * 记录文件上传
     */
    public void recordFileUpload(String fileType, long size, String result) {
        incrementCounter("file.uploads.total",
            "file_type", fileType,
            "result", result
        );
        recordGauge("file.upload.size", size,
            "file_type", fileType
        );
    }

    /**
     * 记录搜索操作
     */
    public void recordSearch(String type, String query, int resultCount) {
        incrementCounter("search.operations.total",
            "type", type
        );
        recordGauge("search.result.count", resultCount,
            "type", type
        );
    }

    /**
     * 记录批量操作
     */
    public void recordBatchOperation(String operation, int total, int success, int failed) {
        incrementCounter("batch.operations.total",
            "operation", operation
        );
        incrementCounter("batch.operations.success", success,
            "operation", operation
        );
        incrementCounter("batch.operations.failed", failed,
            "operation", operation
        );
        recordGauge("batch.operation.success_rate", 
            total > 0 ? (double) success / total : 0.0,
            "operation", operation
        );
    }

    /**
     * 定时操作接口
     */
    @FunctionalInterface
    public interface TimedOperation<T> {
        T execute() throws Exception;
    }
}
