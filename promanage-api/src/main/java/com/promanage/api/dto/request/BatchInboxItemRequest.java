package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 收件箱批量操作请求体（替代 {@code Map<String, Object>} payload）。
 * <p>
 * 承重墙 ADR 0004 / 行业标杆：请求体用强类型 DTO + Bean Validation（{@code @Valid}）。
 * 用于「批量标记已读 / 批量认领 / 批量归档」端点。原请求体可空（{@code required = false}），
 * 故字段均可空，未加 {@code @NotNull}，以保持向后兼容。
 * </p>
 */
@Data
@Schema(description = "收件箱批量操作请求")
public class BatchInboxItemRequest {

    @Schema(description = "收件箱条目 ID 列表", example = "[101, 102]")
    private List<Long> itemIds;
}
