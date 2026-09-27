package com.promanage.api.dto.request;

import lombok.Data;

/**
 * 更新子任务请求 DTO（替代 {@code Map<String, Object>}，PATCH 语义）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO。
 * 字段名与原 Map key（title / assigneeId / completed）保持一致，前端 JSON 向后兼容。
 * </p>
 * <p>
 * 本端点为部分更新（partial update），原实现用 {@code containsKey} 仅更新提供的字段。
 * 因此 <strong>不加 {@code @Valid}</strong>，全部字段可空；Controller 方法体内用
 * {@code request.getXxx() != null} 判定是否提供字段，保留 PATCH 语义。
 * </p>
 */
@Data
public class UpdateSubTaskRequest {

    /** 子任务标题，可空（不提供则不更新） */
    private String title;

    /** 指派人 ID，可空（传 null 表示清除指派人；不提供则不更新） */
    private Long assigneeId;

    /** 是否完成，可空（不提供则不更新） */
    private Boolean completed;
}
