package com.promanage.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 切换子任务完成状态请求 DTO
 * <p>
 * 用于 {@code SubTaskController.toggleSubTaskComplete} 接口，
 * 替代原来的 {@code Map<String, Boolean>}。
 * </p>
 */
@Data
public class ToggleSubTaskCompleteRequest {

    @NotNull(message = "completed 不能为空")
    private Boolean completed;
}
