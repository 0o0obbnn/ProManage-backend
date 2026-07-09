package com.promanage.dto;

import lombok.Data;

/**
 * 更新子任务请求 DTO
 * <p>
 * 用于 {@code SubTaskController.updateSubTask} 接口，
 * 替代原来的 {@code Map<String, Object>}。所有字段均为可选（部分更新语义），
 * 为 {@code null} 时表示不更新对应字段。
 * </p>
 */
@Data
public class UpdateSubTaskRequest {

    /** 新标题；为 null 时不更新 */
    private String title;

    /** 指派人 ID；为 null 时不更新（若需清空指派可显式传 0，由业务约定） */
    private Long assigneeId;

    /** 完成状态；为 null 时不更新 */
    private Boolean completed;
}
