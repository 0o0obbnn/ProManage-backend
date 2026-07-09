package com.promanage.service.job;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JobHandler SPI 单元测试（TD-03）
 * <p>
 * 验证 Registry 的注册、查找、去重、Noop 兜底；以及 JobResult/JobContext 契约。
 * </p>
 */
@DisplayName("TD-03 JobHandler SPI")
class JobHandlerRegistryTest {

    private final NoopJobHandler noop = new NoopJobHandler();

    // ---- 自定义测试 handler ----

    static class ExportHandler implements JobHandler {
        @Override
        public String getType() {
            return "export";
        }

        @Override
        public JobResult execute(JobContext ctx) {
            ctx.updateProgress(0.5);
            ctx.updateProgress(1.0);
            return JobResult.success("{\"url\":\"/files/export.xlsx\"}");
        }
    }

    static class FailingHandler implements JobHandler {
        @Override
        public String getType() {
            return "failing-task";
        }

        @Override
        public JobResult execute(JobContext ctx) {
            return JobResult.failure("数据库连接超时");
        }
    }

    // ---- Registry 注册与查找 ----

    @Test
    @DisplayName("注册多个 handler 后按 type 精确查找")
    void shouldFindRegisteredHandlerByType() {
        JobHandlerRegistry registry = new JobHandlerRegistry(
                List.of(new ExportHandler(), new FailingHandler(), noop), noop);

        assertInstanceOf(ExportHandler.class, registry.find("export"));
        assertInstanceOf(FailingHandler.class, registry.find("failing-task"));
        assertTrue(registry.isRegistered("export"));
        assertTrue(registry.isRegistered("failing-task"));
        assertEquals(2, registry.getRegisteredTypes().size());
    }

    @Test
    @DisplayName("未注册的 type 回退到 NoopJobHandler")
    void unregisteredTypeFallsBackToNoop() {
        JobHandlerRegistry registry = new JobHandlerRegistry(List.of(noop), noop);

        JobHandler found = registry.find("nonexistent");
        assertInstanceOf(NoopJobHandler.class, found);
        assertFalse(registry.isRegistered("nonexistent"));
        assertTrue(registry.getRegisteredTypes().isEmpty());
    }

    @Test
    @DisplayName("重复 type 启动 fail-fast")
    void duplicateTypeThrowsAtStartup() {
        assertThrows(IllegalStateException.class, () ->
                new JobHandlerRegistry(List.of(new ExportHandler(), new ExportHandler()), noop));
    }

    @Test
    @DisplayName("null/blank type 启动 fail-fast")
    void blankTypeThrowsAtStartup() {
        JobHandler badHandler = new JobHandler() {
            @Override
            public String getType() {
                return "";
            }

            @Override
            public JobResult execute(JobContext ctx) {
                return JobResult.success(null);
            }
        };
        assertThrows(IllegalStateException.class, () ->
                new JobHandlerRegistry(List.of(badHandler, noop), noop));
    }

    // ---- JobResult 契约 ----

    @Test
    @DisplayName("JobResult.success 含 resultRef 无 error")
    void successResultContract() {
        JobResult r = JobResult.success("{\"key\":\"value\"}");
        assertEquals(JobResult.Status.SUCCESS, r.status());
        assertEquals("{\"key\":\"value\"}", r.resultRef());
        assertNull(r.error());
    }

    @Test
    @DisplayName("JobResult.failure 含 error 无 resultRef")
    void failureResultContract() {
        JobResult r = JobResult.failure("超时");
        assertEquals(JobResult.Status.FAILED, r.status());
        assertEquals("超时", r.error());
        assertNull(r.resultRef());
    }

    @Test
    @DisplayName("JobResult.failure 带部分 resultRef")
    void failureResultWithPartialResult() {
        JobResult r = JobResult.failure("部分失败", "{\"processed\":42}");
        assertEquals(JobResult.Status.FAILED, r.status());
        assertEquals("部分失败", r.error());
        assertEquals("{\"processed\":42}", r.resultRef());
    }

    // ---- JobContext 进度回调 ----

    @Test
    @DisplayName("JobContext.updateProgress 触发回调")
    void progressCallbackInvoked() {
        BigDecimal[] received = {null};
        JobContext ctx = new JobContext(
                "job-uuid", "export", "{}", 1L, 1L,
                progress -> received[0] = progress
        );
        ctx.updateProgress(0.75);
        assertEquals(0, new BigDecimal("0.75").compareTo(received[0]));
    }

    @Test
    @DisplayName("JobContext.updateProgress(null callback) 不抛异常")
    void nullProgressCallbackSafe() {
        JobContext ctx = new JobContext("job-uuid", "export", "{}", 1L, 1L, null);
        assertDoesNotThrow(() -> ctx.updateProgress(0.5));
    }

    // ---- NoopJobHandler ----

    @Test
    @DisplayName("NoopJobHandler 返回成功 + demo resultRef")
    void noopHandlerReturnsSuccess() {
        JobContext ctx = new JobContext("job-uuid", "unknown-type", "{}", 1L, 1L, null);
        JobResult result = noop.execute(ctx);
        assertEquals(JobResult.Status.SUCCESS, result.status());
        assertNotNull(result.resultRef());
        assertNull(result.error());
    }
}
