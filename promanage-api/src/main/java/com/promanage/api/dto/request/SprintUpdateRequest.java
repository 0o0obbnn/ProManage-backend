package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 更新迭代请求 DTO（替代 {@code Map<String, Object>}）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 字段名与原 Map key（status）保持一致，前端 JSON 向后兼容。
 * </p>
 */
@Data
public class SprintUpdateRequest {

    /** 迭代状态，可空（为空时由后端填充默认值） */
    private String status;
}
