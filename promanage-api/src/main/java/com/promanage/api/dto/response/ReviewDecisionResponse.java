package com.promanage.api.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;
import com.promanage.common.enums.AiThreadStatus;

@Data
@Accessors(chain = true)
@Schema(description = "提交人审决策响应")
public class ReviewDecisionResponse {
    @Schema(description = "LangGraph线程ID", example = "uuid")
    private String threadId;

    @Schema(description = "状态", example = "RESUMED")
    private AiThreadStatus status;

    @Schema(description = "消息", example = "审批意见已提交，Agent 将继续执行")
    private String message;
}
