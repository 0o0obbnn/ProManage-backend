package com.promanage.api.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 创建子任务请求 DTO（替代 {@code Map<String, Object>}）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 字段名与原 Map key（title / assigneeId）保持一致，前端 JSON 向后兼容。
 * </p>
 */
@Data
public class CreateSubTaskRequest {

    @NotBlank(message = "子任务标题不能为空")
    private String title;

    /** 指派人 ID，可空 */
    private Long assigneeId;
}
