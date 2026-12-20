package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.experimental.Accessors;
import java.util.List;
import com.promanage.common.enums.AiReviewAction;

@Data
@Accessors(chain = true)
@Schema(description = "提交人审决策请求")
public class ReviewDecisionRequest {

    @NotNull(message = "审批动作不能为空")
    @Schema(description = "审批动作 (approve/reject/rework)", example = "approve")
    private AiReviewAction action;

    @NotNull(message = "审批人ID不能为空")
    @Schema(description = "审批人ID", example = "42")
    private Long reviewerId;

    @Schema(description = "审批意见", example = "覆盖度良好，同意入库")
    private String comment;

    @Schema(description = "返工指导", example = "补充异常流测试用例")
    private String reworkInstructions;

    @Schema(description = "拒绝原因(如返工/拒绝时)", example = "[\"WRONG_ASSERTION\"]")
    private List<String> rejectionReasons;
}
