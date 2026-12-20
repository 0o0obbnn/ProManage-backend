package com.promanage.service.job;

import java.math.BigDecimal;
import java.util.function.Consumer;

/**
 * 作业执行上下文（ADR-0006 TD-03）。
 * <p>
 * 封装处理器执行期间所需的输入数据与进度回调。由 {@link JobService} 在调用
 * {@link JobHandler#execute(JobContext)} 前构造，传入 jobId、payload 和进度更新回调。
 * </p>
 *
 * @param jobId        对外 UUID（与 tb_job.job_id 对齐）
 * @param type         作业类型（与 tb_job.type 对齐）
 * @param payload      入参 JSON 字符串（处理器自行解析）
 * @param submitterId  提交人 ID
 * @param organizationId 租户 ID
 * @param progressCallback 进度更新回调（接受 0.0~1.0 的 BigDecimal）
 *
 * @author ProManage Team
 * @since 2.0.26
 */
public record JobContext(
        String jobId,
        String type,
        String payload,
        Long submitterId,
        Long organizationId,
        Consumer<BigDecimal> progressCallback
) {

    /**
     * 报告执行进度（会触发 WebSocket 推送 + DB 更新）。
     *
     * @param progress 进度值 0.0~1.0
     */
    public void updateProgress(final BigDecimal progress) {
        if (progressCallback != null) {
            progressCallback.accept(progress);
        }
    }

    /**
     * 报告执行进度（便捷重载，接受 double）。
     *
     * @param progress 进度值 0.0~1.0
     */
    public void updateProgress(final double progress) {
        updateProgress(BigDecimal.valueOf(progress));
    }
}
