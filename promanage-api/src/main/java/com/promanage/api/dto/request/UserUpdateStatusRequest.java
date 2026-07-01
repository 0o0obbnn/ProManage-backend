package com.promanage.api.dto.request;

import com.promanage.common.enums.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 更新用户状态请求DTO
 * <p>
 * 用于更新用户状态的请求参数
 * </p>
 *
 * @author ProManage Team
 * @version 1.0
 * @since 2025-10-08
 */
@Data
@Schema(description = "更新用户状态请求")
public class UserUpdateStatusRequest {

    @NotNull(message = "状态值不能为空")
    @Schema(description = "用户状态：DISABLED-禁用，ACTIVE-启用，LOCKED-锁定", example = "ACTIVE")
    private UserStatus status;
}