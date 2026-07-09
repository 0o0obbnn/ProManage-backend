package com.promanage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serializable;

/**
 * 审批转交请求DTO
 *
 * @author ProManage Team
 */
@Data
@Schema(description = "审批转交请求")
public class ReassignInboxItemRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 目标审批人ID (不能为空)
     */
    @NotNull(message = "目标审批人不能为空")
    @Schema(description = "目标审批人ID", example = "7")
    private Long targetAssigneeId;

    /**
     * 转交说明 (可选)
     */
    @Schema(description = "转交说明", example = "请代为审批")
    private String comment;
}
