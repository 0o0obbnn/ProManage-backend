package com.promanage.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 收件箱审批请求DTO（通过/拒绝共用）
 *
 * @author ProManage Team
 */
@Data
@Schema(description = "收件箱审批请求 (通过/拒绝)")
public class InboxApprovalRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 审批意见 (可选)
     */
    @Schema(description = "审批意见", example = "同意")
    private String comment;
}
