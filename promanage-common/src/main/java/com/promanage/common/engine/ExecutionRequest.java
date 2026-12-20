package com.promanage.common.engine;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.io.Serializable;
import java.util.Map;

/**
 * 测试执行请求契约（ADR0008）。
 * <p>
 * 由调度层（ADR0006 作业框架）构造，传入 {@link TestExecutionEngine#execute(ExecutionRequest)}。
 * 封装引擎执行一次用例所需信息：用例引用、目标引擎、运行环境、引擎参数、回调地址。
 * </p>
 *
 * <p>该契约不直接持久化，仅作运行时传参载体。</p>
 *
 * @author ProManage Team
 * @since 1.0
 */
@Data
@Builder
@Schema(description = "测试执行请求契约")
public class ExecutionRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 被执行的测试用例 ID（对应 {@code tb_test_case.id} / {@code tb_test_execution.test_case_id}）。
     */
    @Schema(description = "测试用例ID", example = "1001")
    private Long testCaseId;

    /**
     * 目标引擎类型标识（ADR0008）：{@code MANUAL / API / UI / DATA / OCR}。
     * <p>调度层据此选择 SPI 实现；引擎实现内可校验与 {@link TestExecutionEngine#engineType()} 一致。</p>
     */
    @Schema(description = "目标引擎类型", example = "API", allowableValues = {"MANUAL", "API", "UI", "DATA", "OCR"})
    private String engineType;

    /**
     * 运行环境标识（如 dev/staging/prod 或自定义环境名），由引擎解析。
     */
    @Schema(description = "运行环境标识", example = "staging")
    private String environment;

    /**
     * 引擎运行参数（自由键值对，如 Karate 的 tags、playwright 的 browser 等）。
     * <p>引擎特定参数，不在此强约束结构；未使用时为空 Map。</p>
     */
    @Schema(description = "引擎运行参数（自由键值对）")
    @Builder.Default
    private Map<String, Object> params = Map.of();

    /**
     * 结果回调地址，对接 ADR0006 作业框架。
     * <p>进程外/异步引擎执行完毕后向该地址回报结果；同步引擎可忽略。可为空。</p>
     */
    @Schema(description = "结果回调地址（对接 ADR0006 作业框架）", example = "https://host/api/jobs/123/callback")
    private String callbackUrl;
}
