package com.promanage.dto;

import lombok.Data;

/**
 * 移动任务请求 DTO
 * <p>
 * 用于 {@code TaskActionController.moveTask} 接口（兼容路径），
 * 替代原来的 {@code Map<String, Object>}。
 * </p>
 * <p>
 * 业务规则：{@code targetProjectId} 优先；为空时回退使用 {@code projectId}，
 * 两者均为空时由 Controller 抛出 BAD_REQUEST。
 * </p>
 */
@Data
public class MoveTaskRequest {

    /** 目标项目 ID（优先字段） */
    private Long targetProjectId;

    /** 目标项目 ID（兼容字段，当 targetProjectId 为空时使用） */
    private Long projectId;
}
