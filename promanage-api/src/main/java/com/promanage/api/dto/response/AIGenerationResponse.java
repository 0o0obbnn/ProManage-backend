package com.promanage.api.dto.response;

import com.promanage.common.enums.JobStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

@Data
@Accessors(chain = true)
@Schema(description = "AI生成测试用例响应")
public class AIGenerationResponse {
    @Schema(description = "任务ID", example = "uuid")
    private String jobId;

    @Schema(description = "LangGraph线程ID", example = "uuid-for-langgraph")
    private String threadId;

    @Schema(description = "任务状态", example = "PENDING")
    private JobStatus status;

    @Schema(description = "创建时间", example = "2026-07-07T14:30:00Z")
    private LocalDateTime createdAt;
}
