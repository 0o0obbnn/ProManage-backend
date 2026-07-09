package com.promanage.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 创建子任务请求 DTO
 * <p>
 * 用于 {@code SubTaskController.createSubTask} 接口，
 * 替代原来的 {@code Map<String, Object>}。
 * </p>
 */
@Data
public class CreateSubTaskRequest {

    @NotBlank(message = "子任务标题不能为空")
    private String title;

    /** 指派人 ID，可空 */
    private Long assigneeId;
}
