package com.promanage.api.dto.response;

import com.promanage.common.enums.JobStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@Accessors(chain = true)
@Schema(description = "查询生成任务状态响应")
public class AIGenerationTaskResponse {
    @Schema(description = "任务ID", example = "uuid")
    private String jobId;

    @Schema(description = "LangGraph线程ID", example = "uuid")
    private String threadId;

    @Schema(description = "任务状态", example = "RUNNING")
    private JobStatus status;

    @Schema(description = "当前节点", example = "extract_test_points")
    private String currentNode;

    @Schema(description = "进度百分比", example = "40")
    private Integer progressPercent;

    @Schema(description = "错误信息", example = "null")
    private String errorMessage;

    @Schema(description = "覆盖率统计")
    private CoverageMetrics coverage;

    @Schema(description = "创建时间", example = "2026-07-07T14:30:00Z")
    private LocalDateTime createdAt;

    @Schema(description = "更新时间", example = "2026-07-07T14:30:10Z")
    private LocalDateTime updatedAt;

    @Data
    @Accessors(chain = true)
    @Schema(description = "覆盖率统计指标")
    public static class CoverageMetrics {
        @Schema(description = "等价类覆盖率", example = "0.85")
        private Double equivalenceCoverage;

        @Schema(description = "边界值覆盖率", example = "0.92")
        private Double boundaryCoverage;

        @Schema(description = "异常路径覆盖率", example = "0.70")
        private Double errorPathCoverage;

        @Schema(description = "业务规则覆盖率", example = "0.0")
        private Double businessRuleCoverage;

        @Schema(description = "总测试点数", example = "23")
        private Integer totalTestPoints;

        @Schema(description = "总特性数", example = "5")
        private Integer totalFeatures;
    }
}
