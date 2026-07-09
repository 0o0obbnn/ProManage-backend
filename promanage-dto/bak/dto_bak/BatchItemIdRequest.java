package com.promanage.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 通用批量收件箱条目 ID 请求体（替代 Map<String, Object> payload）。
 * <p>
 * 用于批量标记已读/认领/归档等仅需 itemIds 列表的端点。
 * 与 {@link BatchIdRequest} 的区别仅在外部字段名（{@code itemIds}）。
 * </p>
 */
@Data
public class BatchItemIdRequest {

    @NotNull(message = "itemIds不能为空")
    private List<Long> itemIds;
}
