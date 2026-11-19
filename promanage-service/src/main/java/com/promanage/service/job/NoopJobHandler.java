package com.promanage.service.job;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 占位作业处理器（ADR-0006 TD-03）。
 * <p>
 * 治理期默认处理器：对任何未注册具体处理器的作业类型，返回"成功但无实际产物"的结果。
 * 替代原 {@code JobService.executeAsync} 中硬编码的 RUNNING→SUCCEEDED 立即成功逻辑。
 * </p>
 * <p>
 * 真实作业类型（export/batch-update/test-execution 等）实现自己的 {@link JobHandler} 并注册后，
 * 自动覆盖本占位（路由表按 type 精确匹配优先）。
 * </p>
 *
 * @author ProManage Team
 * @since 2.0.26
 */
@Slf4j
@Component
public class NoopJobHandler implements JobHandler {

    /** 占位处理器的特殊 type 标识（不会被注册到路由表，仅作 instanceof 判断用） */
    public static final String TYPE = "__noop__";

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public JobResult execute(final JobContext context) {
        log.warn("占位作业处理器执行: jobId={}, type={}（未注册具体处理器，返回 demo 成功）",
                context.jobId(), context.type());
        context.updateProgress(1.0);
        return JobResult.success("{\"demo\":true,\"note\":\"未注册具体 JobHandler，由 NoopJobHandler 占位完成\"}");
    }
}
