package com.promanage.api.dto.request;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 创建文件夹分享请求 DTO
 * <p>
 * 用于 {@code FolderShareController.createShare} 接口，
 * 替代原来的 {@code Map<String, Object>}，提供类型安全和参数校验。
 * </p>
 */
@Data
public class CreateFolderShareRequest {

    @NotNull(message = "被分享用户 ID 不能为空")
    private Long sharedWithUserId;

    private String permissionLevel;

    private String expiresAt;
}
