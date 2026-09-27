package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 切换子任务完成状态请求 DTO（替代 {@code Map<String, Boolean>}）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 字段名与原 Map key（completed）保持一致，前端 JSON 向后兼容。
 * 字段可空，原逻辑用 {@code Boolean.TRUE.equals(completed)} 容忍 null。
 * </p>
 */
@Data
public class ToggleSubTaskRequest {

    /** 是否完成，可空（null 视为 false） */
    private Boolean completed;
}
