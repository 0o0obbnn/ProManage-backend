package com.promanage.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 保存个性化卡片排序请求 DTO
 * <p>
 * 用于 {@code WorkspaceController.saveCardOrder} 接口，
 * 替代原来的 {@code Map<String, Object>}。
 * </p>
 * <p>
 * 注意：{@code cardIds} 为卡片标识符（字符串 slug，如 "pm-projects"），
 * 与 {@link IWorkspaceService#saveCardOrder(Long, String, java.util.List)}
 * 的 {@code List<String>} 参数类型一致，而非数值 ID。
 * </p>
 */
@Data
public class SaveCardOrderRequest {

    @NotNull(message = "cardIds 不能为空")
    private List<String> cardIds;
}
