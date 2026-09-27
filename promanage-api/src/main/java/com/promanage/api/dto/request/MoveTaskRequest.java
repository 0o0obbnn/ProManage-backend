package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 移动任务请求 DTO（替代 {@code Map<String, Object>}）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 字段名与原 Map key（targetProjectId / projectId）保持一致，前端 JSON 向后兼容。
 * 二者均可空，业务校验（至少一个非空）在 Controller 方法体内执行。
 * </p>
 */
@Data
public class MoveTaskRequest {

    /** 目标项目 ID（优先字段），可空 */
    private Long targetProjectId;

    /** 目标项目 ID（兼容前端历史字段），可空 */
    private Long projectId;
}
