package com.promanage.api.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(description = "更新项目成员角色请求")
public class UpdateProjectMemberRoleRequest {

    @NotNull(message = "角色ID不能为空")
    @Schema(description = "项目角色ID", example = "3", requiredMode = Schema.RequiredMode.REQUIRED)
    private Long roleId;
}
