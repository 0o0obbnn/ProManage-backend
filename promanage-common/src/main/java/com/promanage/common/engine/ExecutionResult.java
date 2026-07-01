package com.promanage.common.engine;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.io.Serializable;

/**
 * 测试执行结果契约（ADR0008）。
 * <p>
 * {@link TestExecutionEngine#execute(ExecutionRequest)} 的返回值，承载引擎产出的结构化结果。
 * 字段与 DDL V2.0.18 {@code tb_test_execution} 前瞻列对齐，可直接持久化：
 * </p>
 * <ul>
 *   <li>{@code engine_type}  ← {@link #engineType}</li>
 *   <li>{@code result_json}  ← {@link #resultJson}</li>
 *   <li>{@code artifact_ref} ← {@link #artifactRef}</li>
 * </ul>
 * 状态字段 {@link #status} 对应用例执行结果（PASS/FAIL/SKIPPED 等），由引擎填写。
 *
 * <h3>artifact_ref</h3>
 * 约定为 JSON 文本，承载截图 / 日志 / trace / OCR 文本等产物的 MinIO 引用（复用既有对象存储）。
 *
 * @author ProManage Team
 * @since 1.0
 */
@Data
@Builder
@Schema(description = "测试执行结果契约")
public class ExecutionResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用例结果状态约定取值（字符串，便于各引擎统一）。 */
    public static final String STATUS_PASS = "PASS";
    public static final String STATUS_FAIL = "FAIL";
    public static final String STATUS_ERROR = "ERROR";
    public static final String STATUS_SKIPPED = "SKIPPED";

    /**
     * 执行结果状态：{@value #STATUS_PASS} / {@value #STATUS_FAIL} /
     * {@value #STATUS_ERROR} / {@value #STATUS_SKIPPED}。
     */
    @Schema(description = "执行结果状态", example = "PASS",
            allowableValues = {STATUS_PASS, STATUS_FAIL, STATUS_ERROR, STATUS_SKIPPED})
    private String status;

    /**
     * 产生本结果的引擎类型（对齐 {@code tb_test_execution.engine_type}，varchar(32)）。
     */
    @Schema(description = "引擎类型", example = "API", allowableValues = {"MANUAL", "API", "UI", "DATA", "OCR"})
    private String engineType;

    /**
     * 结构化结果 JSON 文本（对齐 {@code tb_test_execution.result_json}，text）。
     * <p>引擎特定的断言/步骤明细，由各引擎自定义结构；持久化时原样写入。</p>
     */
    @Schema(description = "结构化结果JSON（引擎自定义结构）")
    private String resultJson;

    /**
     * 产物引用 JSON 文本（对齐 {@code tb_test_execution.artifact_ref}，text）。
     * <p>承载截图 / 日志 / trace / OCR 文本等产物的 MinIO 引用。</p>
     */
    @Schema(description = "产物引用JSON（截图/日志/trace/OCR，复用MinIO）")
    private String artifactRef;

    /**
     * 错误信息（status=ERROR/FAIL 时填写）；成功时为 null。
     */
    @Schema(description = "错误信息（失败/异常时填写）")
    private String errorMessage;

    /**
     * 执行耗时（毫秒）；同步执行统计，可选。
     */
    @Schema(description = "执行耗时（毫秒）", example = "1234")
    private Long durationMs;
}
