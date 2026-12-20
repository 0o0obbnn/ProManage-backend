package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 收件箱审批意见请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 用于「审批通过 / 审批拒绝」端点。原请求体可空（{@code required = false}），
 * {@code comment} 可空，故未加 {@code @NotBlank}，仅限长度上限。
 * </p>
 */
@Data
@Schema(description = "收件箱审批意见请求")
public class InboxApprovalCommentRequest {

    @Size(max = 1000, message = "审批意见长度不能超过1000个字符")
    @Schema(description = "审批意见", example = "变更合理，同意")
    private String comment;
}
