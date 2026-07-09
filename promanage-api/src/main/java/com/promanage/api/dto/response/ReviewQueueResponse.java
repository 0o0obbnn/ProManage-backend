package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;
import com.promanage.common.enums.AiThreadStatus;

@Data
@Accessors(chain = true)
@Schema(description = "审核队列项响应")
public class ReviewQueueResponse {
    @Schema(description = "LangGraph线程ID", example = "uuid")
    private String threadId;

    @Schema(description = "任务ID", example = "uuid")
    private String jobId;

    @Schema(description = "项目ID", example = "7")
    private Long projectId;

    @Schema(description = "状态", example = "PENDING_REVIEW")
    private AiThreadStatus status;

    @Schema(description = "草稿数量", example = "12")
    private Integer draftCount;

    @Schema(description = "AI置信度", example = "0.92")
    private Double aiConfidence;

    @Schema(description = "覆盖率摘要", example = "等价类 85% / 边界值 92% / 异常 70%")
    private String coverageSummary;

    @Schema(description = "生成人名称", example = "张三")
    private String generatorName;

    @Schema(description = "创建时间", example = "2026-07-07T14:30:00Z")
    private LocalDateTime createdAt;
}
