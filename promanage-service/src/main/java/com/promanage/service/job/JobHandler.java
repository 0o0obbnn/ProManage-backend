package com.promanage.service.job;

/**
 * 异步作业处理器 SPI（ADR-0006 TD-03 修复）。
 * <p>
 * 按 job type 分发的可插拔处理器抽象。每个作业类型（如 export、batch-update、test-execution）
 * 实现本接口并注册为 Spring Bean，{@link JobHandlerRegistry} 自动发现并按 {@link #getType()} 路由。
 * </p>
 * <p>
 * 接一个新作业类型 = 实现本接口 + 加 @Component，{@link JobService} 零改动。
 * </p>
 *
 * <h3>执行模型</h3>
 * {@link #execute(JobContext)} 在异步线程池中同步执行（由 {@link JobService#executeAsync} 的 @Async 提供）。
 * 处理器应通过 {@link JobContext#updateProgress(java.math.BigDecimal)} 报告进度，
 * 执行完毕返回 {@link JobResult}；异常会被 JobService 捕获并标记作业 FAILED。
 *
 * @author ProManage Team
 * @since 2.0.26
 * @see JobContext
 * @see JobResult
 * @see JobHandlerRegistry
 */
public interface JobHandler {

    /**
     * 声明本处理器处理的作业类型标识。
     * <p>
     * 与 {@code tb_job.type} 列的值对齐（如 "export", "batch-update", "test-execution"）。
     * 一个 type 只能有一个处理器；注册时重复会抛 IllegalStateException。
     * </p>
     *
     * @return 作业类型标识（非 null）
     */
    String getType();

    /**
     * 同步执行作业。
     * <p>
     * 实现约定：
     * <ul>
     *   <li>通过 {@link JobContext#updateProgress} 报告进度（0.0~1.0）。</li>
     *   <li>成功返回 {@link JobResult}（status=SUCCESS）；失败封装进 JobResult（status=FAILED）或抛异常。</li>
     *   <li>尽量不抛异常，将业务错误封装进 JobResult；仅在不可恢复错误时抛出。</li>
     * </ul>
     *
     * @param context 作业执行上下文（非 null，含 payload、jobId、进度回调）
     * @return 执行结果（非 null）
     */
    JobResult execute(JobContext context);
}
