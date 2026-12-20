package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 收件箱审批转交请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 用于「审批转交」端点。原请求体可空（{@code required = false}），字段均可空
 * （缺失时由 service 层处理），故未加 {@code @NotNull}，仅限长度上限。
 * </p>
 */
@Data
@Schema(description = "收件箱审批转交请求")
public class InboxReassignRequest {

    @Schema(description = "转交目标审批人 ID", example = "42")
    private Long targetAssigneeId;

    @Size(max = 1000, message = "审批意见长度不能超过1000个字符")
    @Schema(description = "审批意见", example = "转交张三处理")
    private String comment;
}
