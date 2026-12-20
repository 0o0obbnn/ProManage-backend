package com.promanage.service.job;

/**
 * 作业执行结果（ADR-0006 TD-03）。
 * <p>
 * 处理器执行完毕返回此对象，由 {@link JobService} 持久化到 tb_job
 * （result_ref / error 字段）并做状态转移。
 * </p>
 *
 * @param status    终态：SUCCESS 或 FAILED
 * @param resultRef 结果引用（JSON 字符串或 URL，存入 tb_job.result_ref；FAILED 时可为 null）
 * @param error     错误信息（SUCCESS 时为 null；FAILED 时描述失败原因，存入 tb_job.error）
 *
 * @author ProManage Team
 * @since 2.0.26
 */
public record JobResult(
        Status status,
        String resultRef,
        String error
) {

    /** 作业终态 */
    public enum Status {
        SUCCESS, FAILED
    }

    /**
     * 快捷工厂：成功结果。
     *
     * @param resultRef 结果引用（JSON 或 URL）
     * @return 成功 JobResult
     */
    public static JobResult success(final String resultRef) {
        return new JobResult(Status.SUCCESS, resultRef, null);
    }

    /**
     * 快捷工厂：失败结果。
     *
     * @param error 失败原因
     * @return 失败 JobResult
     */
    public static JobResult failure(final String error) {
        return new JobResult(Status.FAILED, null, error);
    }

    /**
     * 快捷工厂：失败结果（带 resultRef，如部分产物已生成）。
     *
     * @param error     失败原因
     * @param resultRef 部分结果引用
     * @return 失败 JobResult
     */
    public static JobResult failure(final String error, final String resultRef) {
        return new JobResult(Status.FAILED, resultRef, error);
    }
}
