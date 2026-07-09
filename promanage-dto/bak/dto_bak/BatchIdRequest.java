package com.promanage.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 通用批量 ID 请求体（替代 Map<String, Object> payload）。
 * <p>
 * 用于批量删除/批量标记等仅需 ID 列表的端点。
 * </p>
 */
@Data
public class BatchIdRequest {

    @NotNull(message = "ID列表不能为空")
    private List<Long> ids;
}
